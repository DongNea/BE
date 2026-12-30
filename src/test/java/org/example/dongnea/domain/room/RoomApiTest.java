package org.example.dongnea.domain.room;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class RoomApiTest {
    private static final String ME = "/api/rooms/me";
    private static final String PRESETS = ME + "/presets";
    private static final String ITEM = """
            {"userItemId":101,"positionX":1.25,"positionY":2,"scale":1,"flipped":true,"zIndex":2}
            """.strip();
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired ObjectMapper mapper;
    MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        login("1");
        jdbc.update("""
                insert into user(user_id,google_id,email,name,ticket_balance,onboarding_completed)
                values (1,'a','a','owner',45,false),(2,'b','b','other',0,false)
                """);
        jdbc.update("""
                insert into items(id,name,item_type,category,status)
                values (1,'Bed','SIGNATURE','FURNITURE','ACTIVE'),(2,'Rug','CUSTOM','RUG','INACTIVE')
                """);
        jdbc.update("""
                insert into user_items(id,user_id,item_id,acquired_at) values
                (101,1,1,'2026-01-01'),(102,1,1,'2026-01-02'),(103,2,1,'2026-01-03'),(104,1,2,'2026-01-01')
                """);
    }

    void login(String id) {
        var user = User.withUsername(id).password("test").roles("USER").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    void save(String items) throws Exception {
        mvc.perform(put(ME + "/layout").contentType("application/json").content("{\"items\":[" + items + "]}"))
                .andExpect(status().isOk());
        em.flush();
        em.clear();
    }

    long create(int slot) throws Exception {
        var body = mvc.perform(post(PRESETS).contentType("application/json").content("{\"name\":\"A\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.result.slotNumber").value(slot))
                .andReturn().getResponse().getContentAsString();
        em.flush();
        em.clear();
        return mapper.readTree(body).get("result").get("presetId").asLong();
    }

    @Test
    void inventoryAndLayout() throws Exception {
        mvc.perform(get(ME)).andExpect(jsonPath("$.result.ticketBalance").value(45));
        save(ITEM);
        mvc.perform(get("/api/items/owned?category=FURNITURE&itemType=SIGNATURE"))
                .andExpect(jsonPath("$.result[0].ownedCount").value(2))
                .andExpect(jsonPath("$.result[0].placedCount").value(1))
                .andExpect(jsonPath("$.result[0].availableUserItemIds[0]").value(102));
        save(ITEM.replace("1.25", "3.25"));
        mvc.perform(get(ME)).andExpect(jsonPath("$.result.items[0].position.positionX").value(3.25));
        save("");
        mvc.perform(get("/api/items/owned")).andExpect(jsonPath("$.result.length()").value(1))
                .andExpect(jsonPath("$.result[0].placedCount").value(0));
    }

    @Test
    void rejectsDuplicateForeignInactiveAndInvalidScale() throws Exception {
        for (String items : new String[]{ITEM + "," + ITEM, ITEM.replace("101","103"),
                ITEM.replace("101","104"), ITEM.replace("\"scale\":1","\"scale\":0")}) {
            mvc.perform(put(ME + "/layout").contentType("application/json").content("{\"items\":[" + items + "]}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void presetLifecycle() throws Exception {
        save(ITEM);
        String path = PRESETS + "/" + create(1);
        save("");
        mvc.perform(get(PRESETS)).andExpect(jsonPath("$.result.presets[0].items[0].item.name").value("Bed"));
        mvc.perform(patch(path).contentType("application/json").content("{\"name\":\"B\"}"))
                .andExpect(status().isOk());
        mvc.perform(post(path + "/apply")).andExpect(jsonPath("$.result.name").value("B"))
                .andExpect(jsonPath("$.result.items[0].position.flipped").value(true));
        save("");
        mvc.perform(put(path)).andExpect(jsonPath("$.result.items").isEmpty());
        save(ITEM);
        mvc.perform(post(path + "/apply")).andExpect(jsonPath("$.result.items").isEmpty());
        create(2);
        create(3);
        mvc.perform(delete(path)).andExpect(status().isOk());
        create(1);
        mvc.perform(post(PRESETS).contentType("application/json").content("{\"name\":\"D\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void privatePresets() throws Exception {
        long id = create(1);
        login("2");
        mvc.perform(post(PRESETS + "/" + id + "/apply")).andExpect(status().isNotFound());
    }

    @Test
    void sharing() throws Exception {
        save(ITEM);
        var body = mvc.perform(post(ME + "/share")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String url = mapper.readTree(body).get("result").get("shareUrl").asString();
        em.flush();
        em.clear();
        SecurityContextHolder.clearContext();
        var anonymous = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", jakarta.servlet.Filter.class)).build();
        anonymous.perform(get(ME)).andExpect(status().is4xxClientError());
        anonymous.perform(get(url)).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.visitCount").value(1))
                .andExpect(jsonPath("$.result.ticketBalance").doesNotExist())
                .andExpect(jsonPath("$.result.items[0].item.name").value("Bed"))
                .andExpect(jsonPath("$.result.items[0].userItemId").doesNotExist());
        login("1");
        mvc.perform(post(ME + "/share?enabled=false")).andExpect(status().isOk());
        mvc.perform(get(url)).andExpect(status().isNotFound());
    }
}

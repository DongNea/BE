package org.example.dongnea.domain.gacha;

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

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class GachaApiTest {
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
                values (1,'a','a','Alice',20,false),(2,'b','b','Bob',5,false)
                """);
        jdbc.update("""
                insert into items(id,name,item_type,status,creator_id,gacha_shared) values
                (1,'Desk','CUSTOM','ACTIVE',2,true),(2,'Mine','CUSTOM','ACTIVE',1,true),
                (3,'Bed','SIGNATURE','ACTIVE',null,false),(4,'Lamp','CUSTOM','PENDING',2,true),
                (5,'Private','CUSTOM','ACTIVE',2,false)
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

    long draw(int key, int after, boolean first) throws Exception {
        String body = mvc.perform(post("/api/gachas/draw").contentType("application/json").content("""
                {"gachaId":1,"requestId":"00000000-0000-4000-8000-00000000000%d"}
                """.formatted(key))).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.item.itemId").value(1))
                .andExpect(jsonPath("$.result.isNew").value(first))
                .andExpect(jsonPath("$.result.balanceAfter").value(after))
                .andReturn().getResponse().getContentAsString();
        em.flush();
        em.clear();
        return mapper.readTree(body).get("result").get("drawId").asLong();
    }

    @Test
    void catalogDrawRetryAndResults() throws Exception {
        mvc.perform(get("/api/gachas")).andExpect(jsonPath("$.result.gachas[0].items.length()").value(1))
                .andExpect(jsonPath("$.result.gachas[0].probabilityPercent").value(100.0));
        long id = draw(1, 10, true);
        draw(2, 0, false);
        assertEquals(id, draw(1, 10, true));
        assertEquals(0, jdbc.queryForObject("select ticket_balance from user where user_id=1", Integer.class));
        assertEquals(-20, jdbc.queryForObject("select sum(amount) from ticket_transactions", Integer.class));
        assertEquals(2, jdbc.queryForObject("select count(*) from user_items", Integer.class));
        mvc.perform(get("/api/gachas/results/" + id)).andExpect(jsonPath("$.result.isNew").value(true))
                .andExpect(jsonPath("$.result.balanceBefore").value(20));
        mvc.perform(get("/api/items/owned")).andExpect(jsonPath("$.result[0].ownedCount").value(2));
        mvc.perform(get("/api/collections?source=GACHA")).andExpect(jsonPath("$.result.totalElements").value(1));
        login("2");
        mvc.perform(get("/api/gachas/results/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void insufficientTickets() throws Exception {
        login("2");
        rejected("GACHA409_1");
    }

    @Test
    void emptyPool() throws Exception {
        jdbc.update("update items set status='INACTIVE' where id=1");
        rejected("GACHA409_2");
    }

    void rejected(String code) throws Exception {
        mvc.perform(post("/api/gachas/draw").contentType("application/json").content("{\"gachaId\":1}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(code));
        em.flush();
        assertEquals(25, jdbc.queryForObject("select sum(ticket_balance) from user", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from gacha_records", Integer.class));
        assertEquals(0, jdbc.queryForObject("select count(*) from broadcasts", Integer.class));
    }

    @Test
    void latestAndPages() throws Exception {
        mvc.perform(get("/api/broadcasts")).andExpect(jsonPath("$.result.latest").doesNotExist());
        draw(1,10,true);
        draw(2,0,false);
        var response = mvc.perform(get("/api/broadcasts")).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.latest.nickname").value("Alice"))
                .andExpect(jsonPath("$.result.latest.type").value("GACHA"))
                .andReturn().getResponse().getContentAsString();
        long latest = mapper.readTree(response).get("result").get("latest").get("broadcastId").asLong();
        mvc.perform(get("/api/broadcasts/list?size=1")).andExpect(jsonPath("$.result.totalElements").value(2))
                .andExpect(jsonPath("$.result.content[0].broadcastId").value(latest));
        mvc.perform(get("/api/broadcasts/list?size=0")).andExpect(status().isBadRequest());
    }

    @Test
    void publishedReceiptAndCustomCreation() throws Exception {
        jdbc.update("""
                insert into store(store_id,name,category,address,latitude,longitude,is_sponsored)
                values (1,'Cafe','CAFE','Seoul',37,127,false)
                """);
        jdbc.update("update items set store_id=1 where id=3");
        jdbc.update("""
                insert into user_items(id,user_id,item_id,acquired_at,acquisition_type) values
                (101,1,3,current_timestamp,'RECEIPT'),(102,2,1,current_timestamp,'CUSTOM_GENERATION')
                """);
        jdbc.update("insert into broadcasts(user_item_id,created_at) values (101,'2026-01-01'),(102,'2026-01-02')");
        mvc.perform(get("/api/broadcasts/list")).andExpect(jsonPath("$.result.content[0].type").value("CUSTOM_GENERATION"))
                .andExpect(jsonPath("$.result.content[1].storeName").value("Cafe"));
    }
}

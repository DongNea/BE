package org.example.dongnea.domain.item.custom;

import jakarta.persistence.EntityManager;
import org.example.dongnea.common.s3.S3Uploader;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class CustomItemApiTest {
    static final String BASE = "/api/items/custom";
    static final String KEY = "12345678-1234-4321-8000-123456789abc";
    static final String PATH = BASE + "/" + KEY;
    static final String BODY = """
            {"requestId":"%s","color":"#356342","material":"우드","furnitureType":"책상",
             "moods":["앤틱한","클래식한"],"theme":"동화"}
            """.formatted(KEY);
    @Autowired WebApplicationContext context;
    @Autowired CustomItemService service;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired ObjectMapper mapper;
    @MockitoBean CustomImageClient images;
    @MockitoBean S3Uploader storage;
    GenerationWorker worker;
    MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        worker = new GenerationWorker(service, images, storage, mapper);
        jdbc.update("""
                insert into user(user_id, google_id, email, name, ticket_balance, onboarding_completed)
                values (1,'one','one','A',45,false),(2,'two','two','B',10,false)
                """);
        login("1");
        when(images.configured()).thenReturn(true);
        when(images.generate(any())).thenReturn(new byte[]{1});
        when(storage.uploadCustomImage(any())).thenReturn("img1","img2","img3","img4");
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

    void order() throws Exception {
        mvc.perform(post(BASE + "/generate").contentType("application/json").content(BODY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.ticketBalance").value(25));
        em.flush();
        em.clear();
    }

    void runJob() {
        worker.run();
        em.flush();
        em.clear();
    }

    @Test
    void threeFreeRerollsAndNoFourth() throws Exception {
        order();
        order();
        runJob();
        for (int i = 0; i < 3; i++) {
            mvc.perform(post(PATH + "/regenerate?regenerationCount=" + i)).andExpect(status().isOk());
            runJob();
        }
        mvc.perform(get(PATH)).andExpect(jsonPath("$.result.imageUrl").value("img4"))
                .andExpect(jsonPath("$.result.regenerationCount").value(3))
                .andExpect(jsonPath("$.result.ticketBalance").value(25));
        assertEquals(1, jdbc.queryForObject("select count(*) from ticket_transactions", Integer.class));
        mvc.perform(post(PATH + "/regenerate?regenerationCount=3")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CUSTOM409_3"));
    }

    @Test
    void confirmOnceAndShare() throws Exception {
        order();
        runJob();
        for (int i = 0; i < 2; i++) {
            mvc.perform(post(PATH + "/confirm").contentType("application/json").content("{\"shareInGacha\":true}"))
                    .andExpect(jsonPath("$.result.status").value("CONFIRMED"))
                    .andExpect(jsonPath("$.result.userItemId").exists());
            em.flush();
            em.clear();
        }
        mvc.perform(get("/api/items/owned")).andExpect(jsonPath("$.result[0].ownedCount").value(1));
        mvc.perform(get("/api/collections?source=CUSTOM")).andExpect(jsonPath("$.result.totalElements").value(1));
        login("2");
        mvc.perform(get("/api/gachas")).andExpect(jsonPath("$.result.gachas[0].items.length()").value(1));
        mvc.perform(get(PATH)).andExpect(status().isNotFound());
    }

    @Test
    void privateByDefault() throws Exception {
        order();
        runJob();
        mvc.perform(post(PATH + "/confirm").contentType("application/json").content("{}"))
                .andExpect(jsonPath("$.result.shareInGacha").value(false));
        login("2");
        mvc.perform(get("/api/gachas")).andExpect(jsonPath("$.result.gachas[0].items").isEmpty());
    }

    @Test
    void refundOnFailure() throws Exception {
        order();
        when(images.generate(any())).thenThrow(new IllegalStateException());
        runJob();
        mvc.perform(get(PATH)).andExpect(jsonPath("$.result.status").value("FAILED"))
                .andExpect(jsonPath("$.result.ticketBalance").value(45));
        assertEquals(0, jdbc.queryForObject("select sum(amount) from ticket_transactions", Integer.class));
    }

    @Test
    void failedRerollPreservesPreview() throws Exception {
        order();
        runJob();
        mvc.perform(post(PATH + "/regenerate?regenerationCount=0")).andExpect(status().isOk());
        when(storage.uploadCustomImage(any())).thenThrow(new IllegalStateException());
        runJob();
        mvc.perform(get(PATH)).andExpect(jsonPath("$.result.status").value("PREVIEW"))
                .andExpect(jsonPath("$.result.imageUrl").value("img1"))
                .andExpect(jsonPath("$.result.regenerationCount").value(0));
    }

    @Test
    void insufficientBalance() throws Exception {
        login("2");
        mvc.perform(post(BASE + "/generate").contentType("application/json").content(BODY))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CUSTOM409_1"));
        verifyNoInteractions(images);
    }
}

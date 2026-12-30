package org.example.dongnea.domain.collection;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class CollectionApiTest {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        var user = User.withUsername("1").password("test").roles("USER").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        jdbc.update("insert into user(user_id, google_id, email, name,ticket_balance,onboarding_completed) values (1,'a','a','a',0,false),(2,'b','b','b',0,false)");
        jdbc.update("insert into store(store_id,name,category,address,latitude,longitude,is_sponsored) values (1,'Cafe','CAFE','Seoul',37,127,false)");
        jdbc.update("""
                insert into items(id,name,store_id,item_type,category,status,creator_id) values
                (1,'Bed',1,'SIGNATURE','FURNITURE','ACTIVE',null),
                (2,'Lamp',null,'CUSTOM','PROP','ACTIVE',1),
                (3,'Rug',1,'SIGNATURE','RUG','ACTIVE',null),
                (4,'Private',null,'CUSTOM','PROP','ACTIVE',2)
                """);
        jdbc.update("""
                insert into user_items(user_id,item_id,acquired_at,acquisition_type) values
                (1,1,'2026-01-01','RECEIPT'),(1,1,'2026-01-03','GACHA'),
                (1,2,'2026-01-02','CUSTOM_GENERATION'),(2,3,'2026-01-04','RECEIPT')
                """);
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void collectionDocumentation() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/collections'].get.parameters.length()").value(5))
                .andExpect(jsonPath("$.paths['/api/collections'].get.responses['200'].content").exists())
                .andExpect(jsonPath("$.paths['/api/collections/{itemId}'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/collections/summary'].get.summary").value("컬렉션 수집 현황 조회"))
                .andExpect(jsonPath("$.components.schemas.Summary.properties.progressRate.description").exists());
    }

    @Test
    void list() throws Exception {
        mvc.perform(get("/api/collections?size=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.totalElements").value(2))
                .andExpect(jsonPath("$.result.content[0].itemId").value(2));
        mvc.perform(get("/api/collections?sort=OLDEST&category=FURNITURE&source=GACHA"))
                .andExpect(jsonPath("$.result.totalElements").value(1))
                .andExpect(jsonPath("$.result.content[0].itemId").value(1));
        mvc.perform(get("/api/collections?source=SIGNATURE"))
                .andExpect(jsonPath("$.result.totalElements").value(1));
        mvc.perform(get("/api/collections?size=0")).andExpect(status().isBadRequest());
    }

    @Test
    void summary() throws Exception {
        mvc.perform(get("/api/collections/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.collectedCount").value(2))
                .andExpect(jsonPath("$.result.totalCount").value(3))
                .andExpect(jsonPath("$.result.progressRate").value(66.67));
    }

    @Test
    void detail() throws Exception {
        jdbc.update("insert into receipt(receipt_id,user_id,store_id,image_url,amount,purchased_at) values (1,1,1,'a',10,current_timestamp),(2,2,1,'b',20,current_timestamp)");
        jdbc.update("insert into review(receipt_id,keywords) values (1, JSON '[\"nice\"]')");
        mvc.perform(get("/api/collections/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.ownedCount").value(2))
                .andExpect(jsonPath("$.result.visits.visitCount").value(1))
                .andExpect(jsonPath("$.result.reviewKeywords[0]").value("nice"));
        mvc.perform(get("/api/collections/3")).andExpect(status().isNotFound());
    }
}

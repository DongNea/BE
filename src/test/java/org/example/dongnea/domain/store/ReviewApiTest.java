package org.example.dongnea.domain.store;

import jakarta.persistence.EntityManager;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class ReviewApiTest {

    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("insert into user(user_id,google_id,email,name,ticket_balance,onboarding_completed) values "
                + "(801,'r1','r1','Alice',0,true),(802,'r2','r2','Bob',0,true)");
        jdbc.update("insert into store(store_id,name,address,latitude,longitude,is_sponsored) values "
                + "(801,'Sandwich','Seoul',37,127,false),(802,'Other','Seoul',37,127,false)");
        receipt(801, 801, 801);
        receipt(802, 802, 801);
        receipt(803, 801, 802);
        // 801번 영수증으로만 아이템을 얻은 상태
        jdbc.update("insert into items(id,name,item_type,status,store_id) values (801,'Desk','SIGNATURE','ACTIVE',801)");
        jdbc.update("insert into user_items(id,user_id,item_id,receipt_id,acquisition_type,acquired_at) "
                + "values (801,801,801,801,'RECEIPT',current_timestamp)");
        login(801);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 리뷰를_쓰면_매장별로_집계하고_확성기에_공유한다() throws Exception {
        // 같은 키워드를 여러 번 보내도 한 번만 집계
        write(801, "\"메뉴가 다양해요\",\"청결해요\",\"청결해요\"").andExpect(status().isCreated())
                .andExpect(jsonPath("$.result.storeId").value(801))
                .andExpect(jsonPath("$.result.keywords.length()").value(2))
                .andExpect(jsonPath("$.result.broadcastId").isNumber());
        write(803, "\"아늑해요\"").andExpect(status().isCreated())
                .andExpect(jsonPath("$.result.broadcastId").doesNotExist());
        login(802);
        write(802, "\"청결해요\"").andExpect(status().isCreated());

        mvc.perform(get("/api/stores/801/reviews")).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.reviewCount").value(2))
                .andExpect(jsonPath("$.result.keywords.length()").value(2))
                .andExpect(jsonPath("$.result.keywords[0].keyword").value("청결해요"))
                .andExpect(jsonPath("$.result.keywords[0].count").value(2))
                .andExpect(jsonPath("$.result.keywords[1].count").value(1));
        mvc.perform(get("/api/broadcasts")).andExpect(jsonPath("$.result.latest.nickname").value("Alice"))
                .andExpect(jsonPath("$.result.latest.storeName").value("Sandwich"));
    }

    @Test
    void 리뷰가_없는_매장과_없는_매장() throws Exception {
        mvc.perform(get("/api/stores/801/reviews")).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.reviewCount").value(0))
                .andExpect(jsonPath("$.result.keywords.length()").value(0));
        mvc.perform(get("/api/stores/999999/reviews")).andExpect(status().isNotFound());
    }

    @Test
    void 잘못된_리뷰는_저장하지_않는다() throws Exception {
        write(801, "").andExpect(status().isBadRequest());
        write(801, "\"아무 말\"").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REVIEW4001"));
        write(801, "null").andExpect(status().isBadRequest());
        write(802, "\"청결해요\"").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REVIEW4041"));
        assertThat(count("review")).isZero();
    }

    @Test
    void 영수증_하나에_리뷰는_한_번만_쓴다() throws Exception {
        write(801, "\"청결해요\"").andExpect(status().isCreated());
        write(801, "\"아늑해요\"").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW4091"));
        assertThat(count("review")).isEqualTo(1);
        assertThat(count("broadcasts")).isEqualTo(1);
    }

    private ResultActions write(long receiptId, String keywords) throws Exception {
        ResultActions result = mvc.perform(post("/api/reviews").contentType("application/json")
                .content("{\"receiptId\":" + receiptId + ",\"keywords\":[" + keywords + "]}"));
        em.flush();
        em.clear();
        return result;
    }

    private void receipt(long id, long userId, long storeId) {
        jdbc.update("insert into receipt(receipt_id,user_id,store_id,image_url,amount,purchased_at,created_at,updated_at) "
                + "values (?,?,?,'https://r',100,current_timestamp,current_timestamp,current_timestamp)",
                id, userId, storeId);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private void login(long id) {
        var user = User.withUsername(String.valueOf(id)).password("test").roles("USER").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }
}

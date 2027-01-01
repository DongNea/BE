package org.example.dongnea.domain.store;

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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class NearbyStoreApiTest {

    private static final String HERE = "?latitude=35.0&longitude=128.0";

    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("insert into user(user_id,google_id,email,name,ticket_balance,onboarding_completed) values "
                + "(601,'n1','n1','Alice',0,true),(602,'n2','n2','Bob',0,true)");
        var user = User.withUsername("601").password("test").roles("USER").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 반경_안의_아이콘과_내가_얻었는지를_가까운_순으로_조회한다() throws Exception {
        store(601, 35.0040, 128.0, "https://icon/601");     // 약 445m
        store(602, 35.0010, 128.0, "https://icon/602");     // 약 111m
        store(603, 35.0046, 128.0, "https://icon/603");     // 약 512m, 반경 밖
        store(604, 35.0040, 128.0045, "https://icon/604");  // 사각형 안이지만 반경 밖
        store(605, 35.0, 128.0, null);                      // 아무도 방문하지 않아 아이콘이 없음
        acquire(601, 601);
        acquire(601, 601);
        acquire(602, 601);
        acquire(602, 602);

        nearby(HERE).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.length()").value(2))
                .andExpect(jsonPath("$.result[0].storeId").value(602))
                .andExpect(jsonPath("$.result[0].visited").value(false))
                .andExpect(jsonPath("$.result[0].iconUrl").value("https://icon/602"))
                .andExpect(jsonPath("$.result[0].distance").value(111))
                .andExpect(jsonPath("$.result[1].storeId").value(601))
                .andExpect(jsonPath("$.result[1].visited").value(true))
                .andExpect(jsonPath("$.result[1].iconUrl").value("https://icon/601"));
    }

    @Test
    void 주변에_없으면_빈_배열이고_잘못된_위치는_거부한다() throws Exception {
        nearby(HERE).andExpect(status().isOk()).andExpect(jsonPath("$.result.length()").value(0));
        nearby("").andExpect(status().isBadRequest());
        nearby("?latitude=91&longitude=128").andExpect(status().isBadRequest());
        nearby("?latitude=abc&longitude=128").andExpect(status().isBadRequest());
    }

    private ResultActions nearby(String query) throws Exception {
        return mvc.perform(get("/api/stores/nearby" + query));
    }

    private void store(long id, double latitude, double longitude, String iconUrl) {
        jdbc.update("insert into store(store_id,name,address,latitude,longitude,icon_url,is_sponsored) "
                + "values (?,?,'Seoul',?,?,?,false)", id, "매장" + id, latitude, longitude, iconUrl);
        jdbc.update("insert into items(id,name,item_type,status,store_id,signature_slot) "
                + "values (?,'테이블','SIGNATURE','ACTIVE',?,1)", id, id);
    }

    private void acquire(long userId, long itemId) {
        jdbc.update("insert into user_items(user_id,item_id,acquisition_type,acquired_at) "
                + "values (?,?,'RECEIPT',current_timestamp)", userId, itemId);
    }
}

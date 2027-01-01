package org.example.dongnea.domain.store;

import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.store.client.KakaoPlace;
import org.example.dongnea.domain.store.client.KakaoPlaceClient;
import org.example.dongnea.domain.store.enums.StoreCategory;
import org.example.dongnea.domain.store.exception.StoreErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class StoreSearchApiTest {

    private static final String HERE = "&latitude=37.5&longitude=127.0";

    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean KakaoPlaceClient kakaoPlaceClient;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("insert into user(user_id,google_id,email,name,ticket_balance,onboarding_completed) "
                + "values (621,'s1','s1','Alice',0,true)");
        jdbc.update("insert into store(store_id,external_place_id,name,category,address,latitude,longitude,icon_url,"
                + "is_sponsored) values (621,'search-1','저장된 카페','CAFE','Seoul',37.5,127.0,'https://icon',false)");
        var user = User.withUsername("621").password("test").roles("USER").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 저장된_매장은_그대로_주고_처음_보는_매장은_저장해서_준다() throws Exception {
        jdbc.update("insert into items(id,name,item_type,status,store_id,signature_slot) "
                + "values (621,'테이블','SIGNATURE','ACTIVE',621,1)");
        jdbc.update("insert into user_items(user_id,item_id,acquisition_type,acquired_at) "
                + "values (621,621,'RECEIPT',current_timestamp)");
        given(kakaoPlaceClient.searchStores("카페", 37.5, 127.0)).willReturn(List.of(
                new KakaoPlace("search-2", "새 카페", StoreCategory.CAFE, "서울 새 주소",
                        new BigDecimal("37.5010000"), new BigDecimal("127.0010000")),
                new KakaoPlace("search-1", "카카오 이름", StoreCategory.CAFE, "서울",
                        new BigDecimal("37.5000000"), new BigDecimal("127.0000000"))));

        // 두 번 검색해도 한 번만 저장
        for (int i = 0; i < 2; i++) {
            search("?keyword= 카페 " + HERE).andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.length()").value(2))
                    .andExpect(jsonPath("$.result[0].storeId").isNumber())
                    .andExpect(jsonPath("$.result[0].name").value("새 카페"))
                    .andExpect(jsonPath("$.result[0].address").value("서울 새 주소"))
                    .andExpect(jsonPath("$.result[0].iconUrl").isEmpty())
                    .andExpect(jsonPath("$.result[0].imageUrls.length()").value(0))
                    .andExpect(jsonPath("$.result[0].visited").value(false))
                    .andExpect(jsonPath("$.result[1].storeId").value(621))
                    .andExpect(jsonPath("$.result[1].name").value("저장된 카페"))
                    .andExpect(jsonPath("$.result[1].iconUrl").value("https://icon"))
                    .andExpect(jsonPath("$.result[1].visited").value(true));
        }
        assertThat(jdbc.queryForObject("select count(*) from store where external_place_id like 'search-%'",
                Integer.class)).isEqualTo(2);
    }

    @Test
    void 결과가_없거나_요청이_잘못됐거나_카카오가_실패한_경우() throws Exception {
        search("?keyword=없는가게" + HERE).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.length()").value(0));
        search("?keyword= " + HERE).andExpect(status().isBadRequest());
        search("?keyword=카페").andExpect(status().isBadRequest());
        given(kakaoPlaceClient.searchStores("오류", 37.5, 127.0))
                .willThrow(new CustomException(StoreErrorCode.STORE_CHECK_FAILED));
        search("?keyword=오류" + HERE).andExpect(status().isBadGateway());
    }

    @Test
    void 아이콘을_누르면_매장_정보를_조회한다() throws Exception {
        mvc.perform(get("/api/stores/621")).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.name").value("저장된 카페"))
                .andExpect(jsonPath("$.result.address").value("Seoul"))
                .andExpect(jsonPath("$.result.visited").value(false));
        mvc.perform(get("/api/stores/999999")).andExpect(status().isNotFound());
    }

    private ResultActions search(String query) throws Exception {
        return mvc.perform(get("/api/stores/search" + query));
    }
}

package org.example.dongnea.domain.exploration;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class ExplorationApiTest {

    private static final String DECEMBER = "?from=2026-12-01&to=2026-12-31";
    private static final String SETTINGS = "/api/explorations/settings";

    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock clock;
    @Autowired EntityManager em;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jdbc.update("insert into user(user_id,google_id,email,name,ticket_balance,onboarding_completed) values "
                + "(701,'e1','e1','Alice',0,true),(702,'e2','e2','Bob',0,true)");
        // 701-702와 703-704가 각각 가깝고, 두 무리 사이는 702-703이 가장 가까움
        store(701, "서울 중구 세종대로 1", 127.000);
        store(702, "서울 중구 세종대로 2", 127.001);
        store(703, "서울 성북구 종암로 1", 127.010);
        store(704, "서울 성북구 종암로 2", 127.011);
        var user = User.withUsername("701").password("test").roles("USER").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 기간_안의_방문_횟수와_모든_매장을_잇는_선을_조회한다() throws Exception {
        receipt(701, 701, "2026-12-01T00:00:00");
        receipt(701, 702, "2026-12-02T10:00:00");
        receipt(701, 703, "2026-12-05T10:00:00");
        receipt(701, 703, "2026-12-31T23:59:59");
        receipt(701, 704, "2026-12-03T10:00:00");
        // 기간 밖이거나 다른 사용자의 기록
        receipt(701, 701, "2026-11-30T23:59:59");
        receipt(701, 701, "2027-01-01T00:00:00");
        receipt(702, 701, "2026-12-10T10:00:00");

        map(DECEMBER).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.from").value("2026-12-01"))
                .andExpect(jsonPath("$.result.stores.length()").value(4))
                .andExpect(jsonPath("$.result.stores[0].storeId").value(703))
                .andExpect(jsonPath("$.result.stores[0].visitCount").value(2))
                .andExpect(jsonPath("$.result.stores[0].lastVisitedDate").value("2026-12-31"))
                .andExpect(jsonPath("$.result.stores[1].storeId").value(701))
                .andExpect(jsonPath("$.result.stores[1].visitCount").value(1))
                .andExpect(jsonPath("$.result.lines.length()").value(3))
                .andExpect(jsonPath("$.result.lines[0].fromStoreId").value(703))
                .andExpect(jsonPath("$.result.lines[0].toStoreId").value(704))
                .andExpect(jsonPath("$.result.lines[1].fromStoreId").value(703))
                .andExpect(jsonPath("$.result.lines[1].toStoreId").value(702))
                .andExpect(jsonPath("$.result.lines[2].fromStoreId").value(702))
                .andExpect(jsonPath("$.result.lines[2].toStoreId").value(701));

        map(DECEMBER + "&cities=서울").andExpect(jsonPath("$.result.stores.length()").value(4));
        map(DECEMBER + "&cities=부산").andExpect(jsonPath("$.result.stores.length()").value(0));
    }

    @Test
    void 기간을_생략하면_한_달_전부터_오늘까지_조회한다() throws Exception {
        LocalDate today = LocalDate.now(clock);
        receipt(701, 701, today.atStartOfDay().toString());
        receipt(701, 702, today.minusMonths(1).atStartOfDay().toString());
        receipt(701, 703, today.minusMonths(1).minusDays(1).atTime(23, 59).toString());

        map("").andExpect(status().isOk())
                .andExpect(jsonPath("$.result.from").value(today.minusMonths(1).toString()))
                .andExpect(jsonPath("$.result.to").value(today.toString()))
                .andExpect(jsonPath("$.result.stores.length()").value(2))
                .andExpect(jsonPath("$.result.lines.length()").value(1));
        map("?to=2026-12-23").andExpect(jsonPath("$.result.from").value("2026-11-23"));
    }

    @Test
    void 기록이_없거나_기간이_잘못된_경우() throws Exception {
        map(DECEMBER).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.stores.length()").value(0))
                .andExpect(jsonPath("$.result.lines.length()").value(0));
        map("?from=2026-12-31&to=2026-12-01").andExpect(status().isBadRequest());
        map("?from=december").andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @CsvSource({
            "서울 성북구 종암로 17, 서울, 서울",
            "경기 수원시 팔달구 정조로 1, 경기 수원시, 수원시",
            "경기도 양평군 양평읍 1, 경기 양평군, 양평군",
            "경기 광주시 경안로 1, 경기 광주시, 광주시(경기)",
            "전남광주통합특별시 동구 금남로 1, 전남광주, 광주",
            "광주 동구 금남로 1, 전남광주, 광주",
            "전남광주통합특별시 여수시 중앙로 1, 전남광주 여수시, 여수시",
            "전남 여수시 중앙로 1, 전남광주 여수시, 여수시",
            "강원특별자치도 고성군 간성읍 1, 강원 고성군, 고성군(강원)",
            "강원 고성군 간성읍 1, 강원 고성군, 고성군(강원)",
            "경남 고성군 고성읍 1, 경남 고성군, 고성군(경남)",
            "전북특별자치도 전주시 완산구 1, 전북 전주시, 전주시",
            "충청북도 청주시 상당구 1, 충북 청주시, 청주시",
            "세종특별자치시 한누리대로 1, 세종, 세종",
            "울산 울주군 언양읍 1, 울산, 울산",
            "제주특별자치도 제주시 연동 1, 제주 제주시, 제주시"})
    void 주소로_시군을_찾는다(String address, String prefix, String name) throws Exception {
        store(707, address, 127.040);
        receipt(701, 707, "2026-12-01T10:00:00");
        mvc.perform(get("/api/explorations/cities/visited"))
                .andExpect(jsonPath("$.result[0].city").value(prefix))
                .andExpect(jsonPath("$.result[0].name").value(name));
        route(DECEMBER + "&cities=" + prefix).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.visits.length()").value(1));
        for (String other : List.of("서울", "경기 수원시", "전남광주", "강원 고성군", "울산")) {
            if (!other.equals(prefix)) {
                route(DECEMBER + "&cities=" + other).andExpect(jsonPath("$.result.visits.length()").value(0));
            }
        }
    }

    @Test
    void 내가_방문한_시군만_조회한다() throws Exception {
        String url = "/api/explorations/cities/visited";
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(jsonPath("$.result.length()").value(0));

        store(705, "경기 수원시 팔달구 정조로 1", 127.020);
        store(706, "경기 수원시 영통구 광교로 1", 127.030);
        store(707, "경기 양평군 양평읍 1", 127.040);
        store(708, "부산 해운대구 우동 1", 127.050);
        receipt(701, 701, "2025-01-01T10:00:00");
        receipt(701, 705, "2026-12-01T10:00:00");
        receipt(701, 706, "2026-12-02T10:00:00");
        receipt(701, 707, "2026-12-03T10:00:00");
        receipt(702, 708, "2026-12-03T10:00:00");

        // 구가 달라도 같은 시로 묶고, 다른 사용자의 기록은 제외
        mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.length()").value(3))
                .andExpect(jsonPath("$.result[0].city").value("경기 수원시"))
                .andExpect(jsonPath("$.result[0].name").value("수원시"))
                .andExpect(jsonPath("$.result[0].visitCount").value(2))
                .andExpect(jsonPath("$.result[1].city").value("경기 양평군"))
                .andExpect(jsonPath("$.result[2].city").value("서울"))
                .andExpect(jsonPath("$.result[2].name").value("서울"));
    }

    @Test
    void 여러_지역을_고르면_기록을_합쳐_시간_순으로_조회한다() throws Exception {
        store(705, "경기 수원시 팔달구 정조로 1", 127.020);
        store(706, "부산 해운대구 우동 1", 127.030);
        receipt(701, 705, "2026-12-04T10:00:00");
        receipt(701, 701, "2026-12-03T10:00:00");
        receipt(701, 706, "2026-12-02T10:00:00");
        receipt(701, 705, "2026-12-01T10:00:00");
        receipt(701, 705, "2026-11-30T10:00:00");

        for (String cities : List.of("&cities=경기 수원시&cities=서울", "&cities=서울,경기 수원시")) {
            route(DECEMBER + cities).andExpect(status().isOk())
                    .andExpect(jsonPath("$.result.visits.length()").value(3))
                    .andExpect(jsonPath("$.result.visits[0].storeId").value(705))
                    .andExpect(jsonPath("$.result.visits[1].storeId").value(701))
                    .andExpect(jsonPath("$.result.visits[2].storeId").value(705));
            map(DECEMBER + cities).andExpect(jsonPath("$.result.stores.length()").value(2));
        }
        route(DECEMBER + "&cities=부산").andExpect(jsonPath("$.result.visits.length()").value(1));
        route(DECEMBER).andExpect(jsonPath("$.result.visits.length()").value(4));
    }

    @Test
    void 경로는_재방문을_포함해_시간_순으로_조회한다() throws Exception {
        jdbc.update("update user set profile_image_url = 'https://me' where user_id = 701");
        receipt(701, 701, "2026-12-03T10:00:00");
        receipt(701, 703, "2026-12-02T10:00:00");
        receipt(701, 701, "2026-12-01T10:00:00");
        receipt(701, 704, "2026-11-30T10:00:00");
        receipt(702, 702, "2026-12-02T10:00:00");

        route(DECEMBER).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.profileImageUrl").value("https://me"))
                .andExpect(jsonPath("$.result.visits.length()").value(3))
                .andExpect(jsonPath("$.result.visits[0].storeId").value(701))
                .andExpect(jsonPath("$.result.visits[0].visitedAt").value("2026-12-01 10:00:00"))
                .andExpect(jsonPath("$.result.visits[1].storeId").value(703))
                .andExpect(jsonPath("$.result.visits[2].storeId").value(701));
        route(DECEMBER + "&cities=서울").andExpect(jsonPath("$.result.visits.length()").value(3));
        route(DECEMBER + "&cities=없는 지역").andExpect(jsonPath("$.result.visits.length()").value(0));
        route("?from=2026-12-31&to=2026-12-01").andExpect(status().isBadRequest());
    }

    private ResultActions route(String query) throws Exception {
        return mvc.perform(get("/api/explorations/route" + query));
    }

    @Test
    void 도형을_누르면_매장_정보와_내_획득_기록을_조회한다() throws Exception {
        receipt(701, 701, "2026-12-19T10:00:00");
        receipt(701, 701, "2026-10-05T10:00:00");
        receipt(702, 701, "2026-12-30T10:00:00");
        long latest = receiptId(701, "2026-12-19T10:00:00");
        long oldest = receiptId(701, "2026-10-05T10:00:00");
        review(latest, "[\"청결해요\",\"아늑해요\"]");
        review(receiptId(702, "2026-12-30T10:00:00"),
                "[\"청결해요\",\"양이 많아요\",\"뷰가 좋아요\",\"양이 많아요\",\"아늑해요\"]");
        jdbc.update("insert into items(id,name,item_type,status,store_id) values "
                + "(701,'토스터기','SIGNATURE','ACTIVE',701),(702,'다른 매장','SIGNATURE','ACTIVE',702)");
        jdbc.update("insert into user_items(id,user_id,item_id,acquired_at) values (701,701,701,'2026-12-19 10:00:00'),"
                + "(702,701,701,'2026-10-05 10:00:00'),(703,702,701,'2026-01-01 10:00:00'),"
                + "(704,701,702,'2026-01-01 10:00:00')");

        store(701).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.name").value("매장701"))
                .andExpect(jsonPath("$.result.visitCount").value(2))
                .andExpect(jsonPath("$.result.firstVisitedDate").value("2026-10-05"))
                .andExpect(jsonPath("$.result.lastVisitedDate").value("2026-12-19"))
                .andExpect(jsonPath("$.result.reviewableReceiptId").value(oldest))
                .andExpect(jsonPath("$.result.reviewKeywords.length()").value(3))
                .andExpect(jsonPath("$.result.items.length()").value(1))
                .andExpect(jsonPath("$.result.items[0].name").value("토스터기"))
                .andExpect(jsonPath("$.result.items[0].firstAcquiredDate").value("2026-10-05"))
                .andExpect(jsonPath("$.result.items[0].userItemIds.length()").value(2));
    }

    @Test
    void 아이템과_리뷰가_없어도_조회하고_방문하지_않은_매장은_거부한다() throws Exception {
        receipt(701, 701, "2026-12-19T10:00:00");
        receipt(702, 702, "2026-12-19T10:00:00");
        store(701).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.items.length()").value(0))
                .andExpect(jsonPath("$.result.reviewKeywords.length()").value(0));
        review(receiptId(701, "2026-12-19T10:00:00"), "[\"청결해요\"]");
        store(701).andExpect(jsonPath("$.result.reviewableReceiptId").doesNotExist());
        store(702).andExpect(status().isNotFound());
        store(999999).andExpect(status().isNotFound());
    }

    private ResultActions store(long storeId) throws Exception {
        return mvc.perform(get("/api/explorations/stores/" + storeId));
    }

    private long receiptId(long userId, String purchasedAt) {
        return jdbc.queryForObject("select receipt_id from receipt where user_id = ? and purchased_at = ?",
                Long.class, userId, LocalDateTime.parse(purchasedAt));
    }

    private void review(long receiptId, String keywords) {
        jdbc.update("insert into review(receipt_id,keywords,created_at,updated_at) "
                + "values (?,? format json,current_timestamp,current_timestamp)", receiptId, keywords);
    }

    @Test
    void 설정을_저장하지_않았으면_기본값을_조회한다() throws Exception {
        mvc.perform(get(SETTINGS)).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.markerShape").value("CIRCLE"))
                .andExpect(jsonPath("$.result.markerColor").value("#5B463D"))
                .andExpect(jsonPath("$.result.opacity").value(100))
                .andExpect(jsonPath("$.result.showDate").value(true))
                .andExpect(jsonPath("$.result.showRoute").value(true));
        map("").andExpect(jsonPath("$.result.settings.markerShape").value("CIRCLE"));
    }

    @Test
    void 설정을_수정하면_지도를_조회할_때_함께_준다() throws Exception {
        updateSettings("STAR", "#e16f5f", "50", "false").andExpect(status().isOk());
        updateSettings("SQUARE", "#e16f5f", "0", "false").andExpect(status().isOk())
                .andExpect(jsonPath("$.result.markerShape").value("SQUARE"));
        em.flush();
        em.clear();

        map("").andExpect(jsonPath("$.result.settings.markerShape").value("SQUARE"))
                .andExpect(jsonPath("$.result.settings.markerColor").value("#E16F5F"))
                .andExpect(jsonPath("$.result.settings.opacity").value(0))
                .andExpect(jsonPath("$.result.settings.showDate").value(true))
                .andExpect(jsonPath("$.result.settings.showRoute").value(false));
        assertThat(jdbc.queryForList("select user_id from exploration_settings", Long.class)).containsExactly(701L);
        assertThat(jdbc.queryForObject("select updated_at from exploration_settings", LocalDateTime.class)).isNotNull();
    }

    @Test
    void 잘못된_설정은_거부한다() throws Exception {
        updateSettings("HEART", "#E16F5F", "100", "true").andExpect(status().isBadRequest());
        updateSettings("STAR", "red", "100", "true").andExpect(status().isBadRequest());
        updateSettings("STAR", "#E16F5F", "101", "true").andExpect(status().isBadRequest());
        updateSettings("STAR", "#E16F5F", "-1", "true").andExpect(status().isBadRequest());
        updateSettings("STAR", "#E16F5F", "100", "null").andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from exploration_settings", Integer.class)).isZero();
    }

    private ResultActions updateSettings(String shape, String color, String opacity, String showRoute)
            throws Exception {
        return mvc.perform(put(SETTINGS).contentType("application/json").content("""
                {"markerShape":"%s","markerColor":"%s","opacity":%s,"showDate":true,"showRoute":%s}
                """.formatted(shape, color, opacity, showRoute)));
    }

    private ResultActions map(String query) throws Exception {
        return mvc.perform(get("/api/explorations/map" + query));
    }

    private void store(long id, String address, double longitude) {
        jdbc.update("insert into store(store_id,name,address,latitude,longitude,is_sponsored) "
                + "values (?,?,?,37.5,?,false)", id, "매장" + id, address, longitude);
    }

    private void receipt(long userId, long storeId, String purchasedAt) {
        jdbc.update("insert into receipt(user_id,store_id,image_url,amount,purchased_at,created_at,updated_at) "
                        + "values (?,?,'https://r',100,?,current_timestamp,current_timestamp)",
                userId, storeId, LocalDateTime.parse(purchasedAt));
    }
}

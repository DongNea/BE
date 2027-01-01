package org.example.dongnea.domain.dailyQuest;

import org.example.dongnea.common.s3.S3Uploader;
import org.example.dongnea.domain.store.client.BusinessStatus;
import org.example.dongnea.domain.store.client.BusinessStatusClient;
import org.example.dongnea.domain.store.client.KakaoCategory;
import org.example.dongnea.domain.store.client.KakaoPlace;
import org.example.dongnea.domain.store.client.KakaoPlaceClient;
import org.example.dongnea.domain.store.enums.StoreCategory;
import org.example.dongnea.domain.receipt.dto.ReceiptInfo;
import org.example.dongnea.domain.receipt.util.ReceiptOcrClient;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class DailyQuestApiTest {

    private static final String URL = "/api/daily-quests";

    static class MutableClock extends Clock {
        volatile LocalDateTime now;

        @Override public ZoneId getZone() { return ZoneId.of("Asia/Seoul"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now.atZone(getZone()).toInstant(); }
    }

    @TestConfiguration
    static class ClockConfig {
        @Bean @Primary MutableClock testClock() {
            MutableClock clock = new MutableClock();
            clock.now = LocalDateTime.of(2026, 5, 10, 10, 0);
            return clock;
        }
    }

    @MockitoBean ReceiptOcrClient ocrClient;
    @MockitoBean KakaoPlaceClient kakaoPlaceClient;
    @MockitoBean BusinessStatusClient businessStatusClient;
    @MockitoBean S3Uploader s3Uploader;

    @Autowired WebApplicationContext context;
    @Autowired UserRepository userRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired MutableClock clock;
    MockMvc mvc;
    Long userId;

    @BeforeEach
    void setUp() {
        clock.now = LocalDateTime.of(2026, 5, 10, 10, 0);
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        userId = userRepository.save(User.create("google-q", "q@example.com", "사용자")).getId();
        login();
        given(businessStatusClient.getStatus(any())).willReturn(BusinessStatus.ACTIVE);
        given(s3Uploader.upload(any(), any())).willReturn("https://image");
        givenNearby(20);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        for (String table : List.of("ticket_transactions", "daily_quest", "receipt", "store", "user")) {
            jdbc.update("delete from " + table);
        }
    }

    @Test
    void 다섯_개를_한_번만_배정한다() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.assignable").value(true))
                .andExpect(jsonPath("$.result.dailyQuestTime").value("09:00"))
                .andExpect(jsonPath("$.result.quests.length()").value(0));

        assign().andExpect(jsonPath("$.result.assignable").value(false))
                .andExpect(jsonPath("$.result.quests.length()").value(5))
                .andExpect(jsonPath("$.result.quests[0].state").value("AVAILABLE"))
                .andExpect(jsonPath("$.result.quests[0].rewardTickets").value(1))
                .andExpect(jsonPath("$.result.nextAssignAt").value("2026-05-11 09:00:00"));
        List<String> first = questPlaceIds();
        assertThat(first).hasSize(5).doesNotHaveDuplicates();

        clearInvocations(kakaoPlaceClient);
        assign();
        verifyNoInteractions(kakaoPlaceClient);
        assertThat(questPlaceIds()).isEqualTo(first);
    }

    @Test
    void 세_개를_완료하면_나머지는_잠기고_티켓도_더_주지_않는다() throws Exception {
        assign();
        List<String> places = questPlaceIds();
        for (int i = 0; i < 3; i++) {
            verifyReceipt(places.get(i), i).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.result.completedQuest.rewardTickets").value(1))
                    .andExpect(jsonPath("$.result.completedQuest.ticketBalance").value(i + 1));
        }

        // 네 번째는 영수증만 저장됨
        verifyReceipt(places.get(3), 3).andExpect(status().isCreated())
                .andExpect(jsonPath("$.result.completedQuest").doesNotExist());

        mvc.perform(get(URL)).andExpect(jsonPath("$.result.completedCount").value(3))
                .andExpect(jsonPath("$.result.earnedTickets").value(3))
                .andExpect(jsonPath("$.result.ticketBalance").value(3))
                .andExpect(jsonPath("$.result.totalCompletedCount").value(3))
                .andExpect(jsonPath("$.result.quests[2].state").value("COMPLETED"))
                .andExpect(jsonPath("$.result.quests[3].state").value("LOCKED"))
                .andExpect(jsonPath("$.result.quests[4].state").value("LOCKED"))
                .andExpect(jsonPath("$.result.todayVisitedStores.length()").value(3));
        assertThat(jdbc.queryForObject("select sum(amount) from ticket_transactions "
                + "where transaction_type = 'QUEST_REWARD'", Integer.class)).isEqualTo(3);
    }

    @Test
    void 퀘스트가_아닌_매장이나_같은_매장_재방문은_보상이_없다() throws Exception {
        assign();
        verifyReceipt("other", 0).andExpect(jsonPath("$.result.completedQuest").doesNotExist());
        mvc.perform(get(URL)).andExpect(jsonPath("$.result.todayVisitedStores.length()").value(0));
        String place = questPlaceIds().get(0);
        verifyReceipt(place, 1).andExpect(jsonPath("$.result.completedQuest.questId").exists());
        verifyReceipt(place, 2).andExpect(jsonPath("$.result.completedQuest").doesNotExist());
        mvc.perform(get(URL)).andExpect(jsonPath("$.result.todayVisitedStores.length()").value(1));
    }

    @Test
    void 동시에_인증해도_세_개까지만_보상한다() throws Exception {
        assign();
        List<String> places = questPlaceIds();
        // 스레드마다 다른 영수증을 돌려주도록 이미지 내용으로 구분
        given(ocrClient.extract(any(), any())).willAnswer(call -> {
            int index = ((byte[]) call.getArgument(0))[0];
            return receipt(places.get(index), index);
        });
        given(kakaoPlaceClient.findStore(any(), any())).willAnswer(call -> Optional.of(place(call.getArgument(1))));

        ExecutorService executor = Executors.newFixedThreadPool(5);
        try {
            List<Callable<Integer>> requests = IntStream.range(0, 5).<Callable<Integer>>mapToObj(i -> () -> {
                login();
                return mvc.perform(multipart("/api/receipts")
                                .file(new MockMultipartFile("image", "r.jpg", "image/jpeg", new byte[]{(byte) i})))
                        .andReturn().getResponse().getStatus();
            }).toList();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : executor.invokeAll(requests)) {
                statuses.add(result.get());
            }
            assertThat(statuses).containsOnly(201);
        } finally {
            executor.shutdownNow();
        }
        assertThat(jdbc.queryForObject("select ticket_balance from user", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("select count(*) from daily_quest where status = 'COMPLETED'", Integer.class))
                .isEqualTo(3);
    }

    @Test
    void 다음_날_설정_시간에_만료되고_새로_받는다() throws Exception {
        assign();
        String place = questPlaceIds().get(0);

        clock.now = LocalDateTime.of(2026, 5, 11, 8, 59, 59);
        mvc.perform(get(URL)).andExpect(jsonPath("$.result.quests.length()").value(5));

        clock.now = LocalDateTime.of(2026, 5, 11, 9, 0);
        mvc.perform(get(URL)).andExpect(jsonPath("$.result.quests.length()").value(0))
                .andExpect(jsonPath("$.result.assignable").value(true));
        verifyReceipt(place, 0).andExpect(jsonPath("$.result.completedQuest").doesNotExist());
        assign().andExpect(jsonPath("$.result.quests.length()").value(5))
                .andExpect(jsonPath("$.result.nextAssignAt").value("2026-05-12 09:00:00"));
    }

    @Test
    void 설정_시간_전에_받아도_다음_날_설정_시간까지_유효하다() throws Exception {
        clock.now = LocalDateTime.of(2026, 5, 10, 8, 0);
        changeTime("09:30");
        assign().andExpect(jsonPath("$.result.nextAssignAt").value("2026-05-11 09:30:00"));

        // 당일 설정 시간이 지나도 새로 받지 않고 그대로 유지
        clock.now = LocalDateTime.of(2026, 5, 10, 9, 30);
        assign().andExpect(jsonPath("$.result.quests.length()").value(5));
        assertThat(questPlaceIds()).hasSize(5);

        clock.now = LocalDateTime.of(2026, 5, 11, 9, 30);
        assign().andExpect(jsonPath("$.result.nextAssignAt").value("2026-05-12 09:30:00"));
        assertThat(questPlaceIds()).hasSize(10);
    }

    @Test
    void 시간을_바꿔도_같은_날_다시_받을_수_없다() throws Exception {
        assign();
        changeTime("20:00").andExpect(jsonPath("$.result.dailyQuestTime").value("20:00"))
                .andExpect(jsonPath("$.result.quests.length()").value(5))
                .andExpect(jsonPath("$.result.nextAssignAt").value("2026-05-11 20:00:00"));

        // 기존 퀘스트는 원래 시간에 만료되고, 새 시간까지는 받을 수 없음
        clock.now = LocalDateTime.of(2026, 5, 11, 12, 0);
        assign().andExpect(jsonPath("$.result.quests.length()").value(0))
                .andExpect(jsonPath("$.result.assignable").value(false));
        clock.now = LocalDateTime.of(2026, 5, 11, 20, 0);
        assign().andExpect(jsonPath("$.result.quests.length()").value(5));

        // 더 이른 시간으로 바꿔도 진행 중인 퀘스트가 끝난 뒤에 받음
        changeTime("07:00").andExpect(jsonPath("$.result.nextAssignAt").value("2026-05-12 20:00:00"));
    }

    @Test
    void 매장이_부족하면_있는_만큼_만들고_없으면_에러다() throws Exception {
        givenNearby(0);
        assign().andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("QUEST4041"));
        givenNearby(2);
        assign().andExpect(jsonPath("$.result.quests.length()").value(2));
    }

    @Test
    void 잘못된_입력은_거부한다() throws Exception {
        mvc.perform(post(URL).contentType("application/json").content("{\"latitude\":91}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.result.latitude").exists())
                .andExpect(jsonPath("$.result.longitude").exists());
        changeTime("25:00").andExpect(status().isBadRequest());
    }

    private void login() {
        var user = org.springframework.security.core.userdetails.User
                .withUsername(String.valueOf(userId)).password("test").roles("USER").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    private ResultActions assign() throws Exception {
        return mvc.perform(post(URL).contentType("application/json")
                .content("{\"latitude\":37.58,\"longitude\":127.0}"));
    }

    private ResultActions changeTime(String time) throws Exception {
        return mvc.perform(patch(URL + "/time").contentType("application/json")
                .content("{\"dailyQuestTime\":\"" + time + "\"}"));
    }

    private ResultActions verifyReceipt(String placeId, int seconds) throws Exception {
        given(ocrClient.extract(any(), any())).willReturn(receipt(placeId, seconds));
        given(kakaoPlaceClient.findStore(any(), any())).willReturn(Optional.of(place(placeId)));
        return mvc.perform(multipart("/api/receipts")
                .file(new MockMultipartFile("image", "r.jpg", "image/jpeg", new byte[]{1})));
    }

    private ReceiptInfo receipt(String placeId, int seconds) {
        return new ReceiptInfo("1018126409", placeId, "서울", clock.now.withSecond(seconds), 5000, null, null);
    }

    private List<String> questPlaceIds() {
        return jdbc.queryForList("select s.external_place_id from daily_quest q "
                + "join store s on s.store_id = q.store_id order by q.daily_quest_id", String.class);
    }

    private void givenNearby(int count) {
        given(kakaoPlaceClient.findNearby(any(), anyDouble(), anyDouble(), anyInt())).willReturn(List.of());
        given(kakaoPlaceClient.findNearby(eq(KakaoCategory.CAFE), anyDouble(), anyDouble(), anyInt()))
                .willReturn(IntStream.range(0, count).mapToObj(i -> place("p" + i)).toList());
    }

    private static KakaoPlace place(String id) {
        return new KakaoPlace(id, id, StoreCategory.CAFE, "서울",
                new BigDecimal("37.5810000"), new BigDecimal("127.0010000"));
    }
}

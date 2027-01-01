package org.example.dongnea.domain.user;

import org.example.dongnea.common.s3.S3Uploader;
import org.example.dongnea.config.jwt.JwtTokenProvider;
import org.example.dongnea.domain.user.entity.RefreshToken;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.enums.Language;
import org.example.dongnea.domain.user.repository.RefreshTokenRepository;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

// PATCH multipart와 인증 필터까지 확인하기 위해 실제 서버로 테스트
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UserSettingApiTest {

    private static final List<String> TABLES = List.of("broadcasts", "room_items", "room_presets", "rooms",
            "user_items", "ticket_transactions", "gacha_records", "daily_quest", "review", "receipt", "items",
            "store", "exploration_settings", "refresh_token", "user");

    @MockitoBean S3Uploader s3Uploader;
    @Autowired UserRepository userRepository;
    @Autowired RefreshTokenRepository refreshTokenRepository;
    @Autowired JwtTokenProvider jwtTokenProvider;
    @Autowired JdbcTemplate jdbc;
    @Value("${local.server.port}") int port;

    RestClient client;
    long userId;
    long otherId;

    record Result(int status, String body) {}

    @BeforeEach
    void setUp() {
        client = RestClient.builder().requestFactory(new JdkClientHttpRequestFactory())
                .baseUrl("http://localhost:" + port).build();
        userId = saveUser("me", "https://old");
        otherId = saveUser("other", "https://other");
        given(s3Uploader.upload(any(), eq("profile-images"))).willReturn("https://new");
    }

    @AfterEach
    void tearDown() {
        TABLES.forEach(table -> jdbc.update("delete from " + table));
    }

    @Test
    void 내_프로필을_조회한다() {
        Result result = send(HttpMethod.GET, "/api/users/me/profile", null, null);
        assertThat(result.status()).isEqualTo(200);
        assertThat(result.body()).contains("\"nickname\":\"me\"", "\"profileImageUrl\":\"https://old\"");
    }

    @Test
    void 이름과_사진을_바꾸고_기존_사진을_지운다() {
        Result result = updateProfile("새이름", "image/png");
        assertThat(result.status()).isEqualTo(200);
        assertThat(result.body()).contains("새이름", "https://new");
        assertThat(user().getName()).isEqualTo("새이름");
        assertThat(user().getProfileImageUrl()).isEqualTo("https://new");
        verify(s3Uploader).delete("https://old");
        verify(s3Uploader, never()).delete("https://new");
    }

    @Test
    void 사진을_보내지_않으면_기존_사진을_유지한다() {
        Result result = updateProfile("새이름", null);
        assertThat(result.status()).isEqualTo(200);
        assertThat(result.body()).contains("https://old");
        assertThat(user().getName()).isEqualTo("새이름");
        assertThat(user().getProfileImageUrl()).isEqualTo("https://old");
        verifyNoInteractions(s3Uploader);
    }

    @Test
    void 잘못된_프로필은_거부하고_기존_사진을_지우지_않는다() {
        assertThat(updateProfile("감자!", "image/png").body()).contains("MEMBER4001");
        assertThat(updateProfile("새이름", "image/gif").body()).contains("MEMBER4002");
        assertThat(user().getName()).isEqualTo("me");
        verifyNoInteractions(s3Uploader);
    }

    @Test
    void 언어를_바꾼다() {
        assertThat(updateLanguage("{\"language\":\"EN\"}").status()).isEqualTo(200);
        assertThat(user().getLanguage()).isEqualTo(Language.EN);
        assertThat(updateLanguage("{\"language\":\"JP\"}").status()).isEqualTo(400);
        assertThat(updateLanguage("{}").status()).isEqualTo(400);
        assertThat(user().getLanguage()).isEqualTo(Language.EN);
    }

    @Test
    void 로그아웃하면_내_리프레시_토큰만_지운다() {
        assertThat(send(HttpMethod.POST, "/api/auth/logout", null, null).status()).isEqualTo(200);
        assertThat(count("refresh_token", userId)).isZero();
        assertThat(count("refresh_token", otherId)).isEqualTo(1);
    }

    @Test
    void 탈퇴하면_내_데이터만_모두_지운다() {
        insertData();

        assertThat(send(HttpMethod.DELETE, "/api/users/me", null, null).status()).isEqualTo(200);

        for (String table : List.of("rooms", "user_items", "ticket_transactions", "gacha_records",
                "daily_quest", "receipt", "exploration_settings", "refresh_token", "user")) {
            assertThat(count(table, userId)).as(table).isZero();
            assertThat(count(table, otherId)).as(table).isEqualTo(1);
        }
        for (String table : List.of("broadcasts", "room_items", "room_presets", "review")) {
            assertThat(jdbc.queryForObject("select count(*) from " + table, Integer.class)).as(table).isEqualTo(1);
        }
        // 다른 사용자가 가진 아이템은 남기고 아무도 갖지 않은 아이템은 삭제
        assertThat(jdbc.queryForList("select id from items order by id", Long.class)).containsExactly(901L);
        assertThat(jdbc.queryForObject("select creator_id from items where id = 901", Long.class)).isNull();

        verify(s3Uploader).delete("https://old");
        verify(s3Uploader).delete("https://receipt-" + userId);
        verify(s3Uploader, never()).delete("https://other");
        verify(s3Uploader, never()).delete("https://receipt-" + otherId);

        // 탈퇴한 사용자의 토큰은 서버 에러가 아니라 인증 실패로 처리
        assertThat(updateLanguage("{\"language\":\"EN\"}").status()).isEqualTo(403);
        assertThat(send(HttpMethod.POST, "/api/auth/reissue", MediaType.APPLICATION_JSON,
                "{\"refreshToken\":\"x\"}").status()).isEqualTo(401);
    }

    // 두 사용자에게 같은 종류의 데이터를 하나씩 생성
    private void insertData() {
        jdbc.update("insert into store(store_id,name,address,latitude,longitude,is_sponsored) "
                + "values (900,'Cafe','Seoul',37,127,false)");
        jdbc.update("insert into items(id,name,creator_id) values (901,'Shared',?),(902,'Mine',?)", userId, userId);
        for (long id : List.of(userId, otherId)) {
            long key = id == userId ? 910 : 920;
            jdbc.update("insert into receipt(receipt_id,user_id,store_id,image_url,amount,purchased_at,created_at,updated_at) "
                    + "values (?,?,900,?,100,current_timestamp,current_timestamp,current_timestamp)",
                    key, id, "https://receipt-" + id);
            jdbc.update("insert into review(review_id,receipt_id,keywords,created_at,updated_at) "
                    + "values (?,?,'[]' format json,current_timestamp,current_timestamp)", key, key);
            jdbc.update("insert into daily_quest(daily_quest_id,user_id,store_id,receipt_id,title,quest_date,"
                    + "reward_tickets,status,expires_at,created_at,updated_at) values (?,?,900,?,'quest',current_date,1,"
                    + "'COMPLETED',current_timestamp,current_timestamp,current_timestamp)", key, id, key);
            jdbc.update("insert into gacha_records(id,user_id,item_id,request_id,first_acquisition,cost,balance_after) "
                    + "values (?,?,901,'request',true,10,0)", key, id);
            jdbc.update("insert into ticket_transactions(id,user_id,gacha_record_id,daily_quest_id,amount,balance_after) "
                    + "values (?,?,?,?,1,1)", key, id, key, key);
            jdbc.update("insert into user_items(id,user_id,item_id,receipt_id,gacha_record_id,acquired_at) "
                    + "values (?,?,901,?,?,current_timestamp)", key, id, key, key);
            jdbc.update("insert into broadcasts(id,user_item_id,created_at) values (?,?,current_timestamp)", key, key);
            jdbc.update("insert into exploration_settings(user_id,marker_shape,marker_color,show_date,show_route,opacity) "
                    + "values (?,'STAR','#000000',true,true,100)", id);
            jdbc.update("insert into rooms(id,user_id,name,visit_count) values (?,?,'room',0)", key, id);
            jdbc.update("insert into room_items(room_id,user_item_id,positionx,positiony,rotation,scale,z_index,flipped) "
                    + "values (?,?,0,0,0,1,0,false)", key, key);
            jdbc.update("insert into room_presets(id,room_id,slot_number,name,layout_data) values (?,?,1,'p','[]')",
                    key, key);
        }
    }

    private long saveUser(String name, String imageUrl) {
        User user = User.create("google-" + name, name + "@example.com", name);
        user.updateProfileImageUrl(imageUrl);
        user = userRepository.save(user);
        refreshTokenRepository.save(RefreshToken.createRefreshToken(
                "token-" + name, user, LocalDateTime.now().plusDays(1)));
        return user.getId();
    }

    private User user() {
        return userRepository.findById(userId).orElseThrow();
    }

    private int count(String table, long id) {
        return jdbc.queryForObject("select count(*) from " + table + " where user_id = ?", Integer.class, id);
    }

    private Result updateProfile(String nickname, String imageType) {
        var parts = new LinkedMultiValueMap<String, Object>();
        HttpHeaders text = new HttpHeaders();
        text.setContentType(new MediaType("text", "plain", StandardCharsets.UTF_8));
        parts.add("nickname", new HttpEntity<>(nickname, text));
        if (imageType != null) {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(imageType));
            parts.add("profileImage", new HttpEntity<>(new ByteArrayResource(new byte[]{1}) {
                @Override
                public String getFilename() {
                    return "me.png";
                }
            }, headers));
        }
        return send(HttpMethod.PATCH, "/api/users/me/profile", MediaType.MULTIPART_FORM_DATA, parts);
    }

    private Result updateLanguage(String json) {
        return send(HttpMethod.PATCH, "/api/users/me/language", MediaType.APPLICATION_JSON, json);
    }

    private Result send(HttpMethod method, String uri, MediaType type, Object body) {
        var request = client.method(method).uri(uri)
                .header("Authorization", "Bearer " + jwtTokenProvider.createAccessToken(userId));
        if (body != null) {
            request.contentType(type).body(body);
        }
        return request.exchange((req, res) -> new Result(res.getStatusCode().value(),
                new String(res.getBody().readAllBytes(), StandardCharsets.UTF_8)));
    }
}

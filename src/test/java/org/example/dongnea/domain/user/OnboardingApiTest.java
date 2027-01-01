package org.example.dongnea.domain.user;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import org.example.dongnea.common.s3.S3Uploader;
import org.example.dongnea.domain.exploration.enums.MarkerShape;
import org.example.dongnea.domain.exploration.repository.ExplorationSettingRepository;
import org.example.dongnea.domain.user.dto.response.GoogleLoginResponse;
import org.example.dongnea.domain.user.dto.response.TokenRefreshResponse;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.enums.Language;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class OnboardingApiTest {

    private static final MockMultipartFile IMAGE =
            new MockMultipartFile("profileImage", "me.png", "image/png", new byte[]{1});

    @MockitoBean S3Uploader s3Uploader;
    @MockitoBean GoogleIdTokenVerifier googleIdTokenVerifier;
    @Autowired WebApplicationContext context;
    @Autowired UserRepository userRepository;
    @Autowired ExplorationSettingRepository explorationSettingRepository;
    MockMvc mvc;
    Long userId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        userId = userRepository.save(User.create("google-o", "o@example.com", "Google Name")).getId();
        var user = org.springframework.security.core.userdetails.User
                .withUsername(String.valueOf(userId)).password("test").roles("USER").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        given(s3Uploader.upload(any(), eq("profile-images"))).willReturn("https://image");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        explorationSettingRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void 온보딩_정보를_저장한다() throws Exception {
        assertThat(login().onboardingCompleted()).isFalse();
        assertThat(login().name()).isEqualTo("Google Name");

        submit("감자맛쥐", "EN", "true", IMAGE).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.nickname").value("감자맛쥐"))
                .andExpect(jsonPath("$.result.profileImageUrl").value("https://image"))
                .andExpect(jsonPath("$.result.onboardingCompleted").value(true));

        User user = user();
        assertThat(user.getName()).isEqualTo("감자맛쥐");
        assertThat(user.getLanguage()).isEqualTo(Language.EN);
        assertThat(user.getConsentAt()).isNotNull();
        assertThat(user.getConsentVersion()).isNotBlank();
        assertThat(login().onboardingCompleted()).isTrue();
    }

    @Test
    void 구글_프로필_이미지로_가입하고_온보딩에서_바꿀_수_있다() throws Exception {
        googleLogin("https://google/photo").andExpect(status().isOk())
                .andExpect(jsonPath("$.result.isNewUser").value(true))
                .andExpect(jsonPath("$.result.profileImageUrl").value("https://google/photo"));
        loginAsGoogleUser();

        submit("감자맛쥐", "KO", "true", IMAGE).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.profileImageUrl").value("https://image"));

        // 다시 로그인해도 직접 바꾼 이미지를 덮어쓰지 않음
        googleLogin("https://google/changed")
                .andExpect(jsonPath("$.result.isNewUser").value(false))
                .andExpect(jsonPath("$.result.profileImageUrl").value("https://image"));
    }

    @Test
    void 가입하면_탐험_지도_설정을_기본값으로_한_번만_생성한다() throws Exception {
        googleLogin(null).andExpect(status().isOk());
        loginAsGoogleUser();
        assertThat(explorationSettingRepository.findByUserId(userId)).hasValueSatisfying(setting -> {
            assertThat(setting.getMarkerShape()).isEqualTo(MarkerShape.CIRCLE);
            assertThat(setting.getMarkerColor()).isEqualTo("#5B463D");
            assertThat(setting.getOpacity()).isEqualTo(100);
            assertThat(setting.isShowDate()).isTrue();
            assertThat(setting.isShowRoute()).isTrue();
        });

        googleLogin(null).andExpect(status().isOk());
        assertThat(explorationSettingRepository.count()).isEqualTo(1);
    }

    @Test
    void 온보딩에서_이미지를_고르지_않으면_구글_이미지를_유지한다() throws Exception {
        googleLogin("https://google/photo");
        loginAsGoogleUser();
        submit("감자맛쥐", "KO", "true", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.profileImageUrl").value("https://google/photo"));
        verifyNoInteractions(s3Uploader);
    }

    @Test
    void 이미지_없이_가입하고_닉네임은_중복될_수_있다() throws Exception {
        userRepository.save(User.create("google-p", "p@example.com", "감자맛쥐"));
        submit("감자맛쥐", "KO", "true", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.result.profileImageUrl").doesNotExist());
        verifyNoInteractions(s3Uploader);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "감", "열한글자가넘는긴닉네임", "감자 맛쥐", "감자!", "ㄱㄴ"})
    void 형식에_맞지_않는_닉네임은_거부한다(String nickname) throws Exception {
        submit(nickname, "KO", "true", IMAGE).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MEMBER4001"));
        verifyNoInteractions(s3Uploader);
        assertThat(user().isOnboardingCompleted()).isFalse();
    }

    @Test
    void 잘못된_입력은_거부한다() throws Exception {
        submit("감자맛쥐", "KO", "false", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.result.agreed").exists());
        submit("감자맛쥐", "JP", "true", null).andExpect(status().isBadRequest());
        submit("감자맛쥐", "KO", "true", new MockMultipartFile("profileImage", "a.gif", "image/gif", new byte[]{1}))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MEMBER4002"));
        assertThat(user().isOnboardingCompleted()).isFalse();
    }

    @Test
    void 이미_완료했으면_거부하고_올린_이미지를_지운다() throws Exception {
        submit("감자맛쥐", "KO", "true", null);
        submit("다른이름", "EN", "true", IMAGE).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER4092"));
        verify(s3Uploader).delete("https://image");
        assertThat(user().getName()).isEqualTo("감자맛쥐");
    }

    private ResultActions googleLogin(String picture) throws Exception {
        GoogleIdToken.Payload payload = new GoogleIdToken.Payload();
        payload.setSubject("google-new");
        payload.setEmail("new@example.com");
        payload.setEmailVerified(true);
        payload.set("name", "New User");
        payload.set("picture", picture);
        GoogleIdToken token = mock(GoogleIdToken.class);
        given(token.getPayload()).willReturn(payload);
        given(googleIdTokenVerifier.verify("id-token")).willReturn(token);
        return mvc.perform(post("/api/auth/login/google").contentType("application/json")
                .content("{\"idToken\":\"id-token\"}"));
    }

    private void loginAsGoogleUser() {
        userId = userRepository.findByGoogleId("google-new").orElseThrow().getId();
        var user = org.springframework.security.core.userdetails.User
                .withUsername(String.valueOf(userId)).password("test").roles("USER").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    private ResultActions submit(String nickname, String language, String agreed, MockMultipartFile image)
            throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart("/api/onboarding");
        if (image != null) {
            request.file(image);
        }
        return mvc.perform(request.param("nickname", nickname).param("language", language).param("agreed", agreed));
    }

    private User user() {
        return userRepository.findById(userId).orElseThrow();
    }

    private GoogleLoginResponse login() {
        return GoogleLoginResponse.of(user(), TokenRefreshResponse.of("a", "r", 1), false);
    }
}

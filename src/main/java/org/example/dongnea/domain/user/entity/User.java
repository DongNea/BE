package org.example.dongnea.domain.user.entity;

import jakarta.persistence.*;
import lombok.*;
import org.example.dongnea.common.entity.BaseEntity;
import org.example.dongnea.domain.user.enums.Language;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "user")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder(access = AccessLevel.PRIVATE)
public class User extends BaseEntity {

    private static final LocalTime DEFAULT_DAILY_QUEST_TIME = LocalTime.of(9, 0);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long id;

    @Column(name = "google_id", nullable = false, unique = true, length = 255)
    private String googleId;

    @Column(name = "email", nullable = false, unique = true, length = 255)
    private String email;

    // 닉네임. 온보딩 전에는 구글 계정 이름
    @Column(name = "name", nullable = false, length = 30)
    private String name;

    // 프로필 이미지
    @Column(name = "profile_image_url", length = 2048)
    private String profileImageUrl;

    // 보유 티켓 수
    @Column(name = "ticket_balance", nullable = false)
    private int ticketBalance;

    // 개인정보 동의일시
    @Column(name = "consent_at")
    private LocalDateTime consentAt;

    // 동의한 약관 버전
    @Column(name = "consent_version", length = 30)
    private String consentVersion;

    // 온보딩 여부
    @Column(name = "onboarding_completed", nullable = false)
    private boolean onboardingCompleted;

    // 사용할 언어 (설정하지 않았으면 null)
    @Enumerated(EnumType.STRING)
    @Column(name = "language")
    private Language language;

    // 매일 일일 퀘스트를 받을 시간 (설정하지 않았으면 null)
    @Column(name = "daily_quest_time")
    private LocalTime dailyQuestTime;

    @Builder.Default
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RefreshToken> refreshTokens = new ArrayList<>();

    public static User create(String googleId, String email, String name) {
        return User.builder()
                .googleId(googleId)
                .email(email)
                .name(name)
                .ticketBalance(0)
                .onboardingCompleted(false)
                .build();
    }

    public void spendTickets(int amount) {
        if (amount <= 0 || ticketBalance < amount) {
            throw new IllegalArgumentException("티켓 사용량이 올바르지 않습니다.");
        }
        ticketBalance -= amount;
    }

    public void addTickets(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("티켓 지급량이 올바르지 않습니다.");
        }
        ticketBalance += amount;
    }

    // 설정하지 않은 사용자는 한국어를 사용
    public Language getLanguage() {
        return language == null ? Language.KO : language;
    }

    // profileImageUrl이 null이면 가입할 때 등록한 구글 프로필 이미지 유지
    public void completeOnboarding(String nickname, Language language, String profileImageUrl,
                                   String consentVersion, LocalDateTime consentAt) {
        this.name = nickname;
        this.language = language;
        if (profileImageUrl != null) {
            this.profileImageUrl = profileImageUrl;
        }
        this.consentVersion = consentVersion;
        this.consentAt = consentAt;
        this.onboardingCompleted = true;
    }

    // 설정하지 않은 사용자는 기본 시간을 사용
    public LocalTime getDailyQuestTime() {
        return dailyQuestTime == null ? DEFAULT_DAILY_QUEST_TIME : dailyQuestTime;
    }

    public void updateDailyQuestTime(LocalTime dailyQuestTime) {
        this.dailyQuestTime = dailyQuestTime.truncatedTo(ChronoUnit.MINUTES);
    }

    // 닉네임 수정
    public void updateName(String name) {
        this.name = name;
    }

    public void updateProfileImageUrl(String profileImageUrl) {
        this.profileImageUrl = profileImageUrl;
    }

    public void updateLanguage(Language language) {
        this.language = language;
    }
}

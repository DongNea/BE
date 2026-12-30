package org.example.dongnea.domain.user.entity;

import jakarta.persistence.*;
import lombok.*;
import org.example.dongnea.common.entity.BaseEntity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "user")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder(access = AccessLevel.PRIVATE)
public class User extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long id;

    @Column(name = "google_id", nullable = false, unique = true, length = 255)
    private String googleId;

    @Column(name = "email", nullable = false, unique = true, length = 255)
    private String email;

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

    // 닉네임 수정
    public void updateName(String name) {
        this.name = name;
    }
}

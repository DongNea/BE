package org.example.dongnea.domain.exploration.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.example.dongnea.domain.exploration.enums.MarkerShape;
import org.example.dongnea.domain.user.entity.User;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

// 탐험 기록 지도 설정. 회원가입할 때 기본값으로 생성
@Entity
@Table(name = "exploration_settings")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ExplorationSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "exploration_settings_id")
    private Long id;

    // 사용자당 하나만 저장
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    // 기록 표시 모양
    @Enumerated(EnumType.STRING)
    @Column(name = "marker_shape", nullable = false)
    private MarkerShape markerShape = MarkerShape.CIRCLE;

    // 기록 표시 색상 (#RRGGBB)
    @Column(name = "marker_color", nullable = false, length = 7)
    private String markerColor = "#5B463D";

    // 날짜 표시 여부
    @Column(name = "show_date", nullable = false)
    private boolean showDate = true;

    // 경로선 표시 여부
    @Column(name = "show_route", nullable = false)
    private boolean showRoute = true;

    // 색상 불투명도 (0~100)
    @Column(name = "opacity", nullable = false, columnDefinition = "TINYINT")
    private int opacity = 100;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public static ExplorationSetting createDefault(User user) {
        ExplorationSetting setting = new ExplorationSetting();
        setting.user = user;
        return setting;
    }

    public void update(MarkerShape markerShape, String markerColor, int opacity,
                       boolean showDate, boolean showRoute) {
        this.markerShape = markerShape;
        this.markerColor = markerColor;
        this.opacity = opacity;
        this.showDate = showDate;
        this.showRoute = showRoute;
    }
}

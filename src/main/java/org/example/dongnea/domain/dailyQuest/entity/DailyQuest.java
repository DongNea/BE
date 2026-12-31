package org.example.dongnea.domain.dailyQuest.entity;

import jakarta.persistence.*;
import lombok.*;
import org.example.dongnea.common.entity.BaseEntity;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.receipt.entity.Receipt;
import org.example.dongnea.domain.receipt.enums.QuestStatus;
import org.example.dongnea.domain.user.entity.User;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "daily_quest")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder(access = AccessLevel.PRIVATE)
public class DailyQuest extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "daily_quest_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 대상 매장
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "store_id", nullable = false)
    private Store store;

    // 인증 영수증 (퀘스트 완료 전에는 null)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receipt_id")
    private Receipt receipt;

    @Column(name = "title", nullable = false, length = 100)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    // 퀘스트 제공 날짜
    @Column(name = "quest_date", nullable = false)
    private LocalDate questDate;

    // 보상 티켓 수
    @Column(name = "reward_tickets", nullable = false)
    private int rewardTickets;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private QuestStatus status;

    // 퀘스트 완료 일시 (퀘스트 완료 전에는 null)
    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    // 퀘스트 만료 일시
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    public static DailyQuest create(User user, Store store, String title, String description,
                                    LocalDate questDate, int rewardTickets, LocalDateTime expiresAt) {
        return DailyQuest.builder()
                .user(user)
                .store(store)
                .title(title)
                .description(description)
                .questDate(questDate)
                .rewardTickets(rewardTickets)
                .status(QuestStatus.OFFERED)
                .expiresAt(expiresAt)
                .build();
    }

    public void complete(Receipt receipt, LocalDateTime completedAt) {
        this.receipt = receipt;
        this.completedAt = completedAt;
        this.status = QuestStatus.COMPLETED;
    }
}

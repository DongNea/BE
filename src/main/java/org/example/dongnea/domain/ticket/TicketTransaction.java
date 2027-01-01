package org.example.dongnea.domain.ticket;

import jakarta.persistence.*;
import org.example.dongnea.domain.dailyQuest.entity.DailyQuest;
import org.example.dongnea.domain.gacha.GachaRecord;
import org.example.dongnea.domain.user.entity.User;
import java.time.LocalDateTime;

@Entity
@Table(name = "ticket_transactions")
public class TicketTransaction {
    public enum Type { QUEST_REWARD, GACHA_SPEND, CUSTOM_ITEM_SPEND, CUSTOM_ITEM_REFUND }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "gacha_record_id", unique = true)
    private GachaRecord draw;
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "daily_quest_id", unique = true)
    private DailyQuest quest;
    private Long generationRequestId;
    @Enumerated(EnumType.STRING)
    private Type transactionType;
    private int amount;
    private int balanceAfter;
    private LocalDateTime createdAt;

    protected TicketTransaction() {}

    public TicketTransaction(User owner, Long generationRequestId, int delta, LocalDateTime now) {
        this.user = owner;
        this.generationRequestId = generationRequestId;
        transactionType = delta < 0 ? Type.CUSTOM_ITEM_SPEND : Type.CUSTOM_ITEM_REFUND;
        amount = delta;
        balanceAfter = owner.getTicketBalance();
        createdAt = now;
    }

    public TicketTransaction(GachaRecord draw) {
        this.draw = draw;
        user = draw.getUser();
        transactionType = Type.GACHA_SPEND;
        amount = -draw.getCost();
        balanceAfter = draw.getBalanceAfter();
        createdAt = draw.getCreatedAt();
    }

    // 사용자에게 티켓을 지급한 뒤에 생성해야 balanceAfter가 맞음
    public TicketTransaction(DailyQuest quest) {
        this.quest = quest;
        user = quest.getUser();
        transactionType = Type.QUEST_REWARD;
        amount = quest.getRewardTickets();
        balanceAfter = user.getTicketBalance();
        createdAt = quest.getCompletedAt();
    }
}

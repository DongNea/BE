package org.example.dongnea.domain.ticket;

import jakarta.persistence.*;
import org.example.dongnea.domain.gacha.GachaRecord;
import org.example.dongnea.domain.user.entity.User;
import java.time.LocalDateTime;

@Entity
@Table(name = "ticket_transactions")
public class TicketTransaction {
    public enum Type { QUEST_REWARD, GACHA_SPEND, CUSTOM_ITEM_SPEND }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "gacha_record_id", unique = true)
    private GachaRecord draw;
    @Enumerated(EnumType.STRING)
    private Type transactionType;
    private int amount;
    private int balanceAfter;
    private LocalDateTime createdAt;

    protected TicketTransaction() {}

    public TicketTransaction(GachaRecord draw) {
        this.draw = draw;
        user = draw.getUser();
        transactionType = Type.GACHA_SPEND;
        amount = -draw.getCost();
        balanceAfter = draw.getBalanceAfter();
        createdAt = draw.getCreatedAt();
    }
}

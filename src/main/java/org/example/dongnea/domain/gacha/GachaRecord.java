package org.example.dongnea.domain.gacha;

import jakarta.persistence.*;
import lombok.Getter;
import org.example.dongnea.domain.item.entity.Item;
import org.example.dongnea.domain.user.entity.User;
import java.time.LocalDateTime;

@Entity
@Getter
@Table(name = "gacha_records", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "request_id"}))
public class GachaRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id")
    private Item item;
    @Column(name = "request_id", nullable = false, length = 36)
    private String requestId;
    private boolean firstAcquisition;
    private int cost;
    private int balanceAfter;
    private LocalDateTime createdAt;

    protected GachaRecord() {}

    GachaRecord(User user, Item item, String key, boolean first, int cost, LocalDateTime now) {
        this.user = user;
        this.item = item;
        requestId = key;
        firstAcquisition = first;
        this.cost = cost;
        balanceAfter = user.getTicketBalance();
        createdAt = now;
    }
}

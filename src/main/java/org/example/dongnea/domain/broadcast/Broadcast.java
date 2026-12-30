package org.example.dongnea.domain.broadcast;

import jakarta.persistence.*;
import lombok.Getter;
import org.example.dongnea.domain.item.entity.UserItem;
import java.time.LocalDateTime;

@Entity
@Getter
@Table(name = "broadcasts", indexes = @Index(columnList = "created_at,id"))
public class Broadcast {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_item_id", unique = true)
    private UserItem userItem;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected Broadcast() {}

    public Broadcast(UserItem copy, LocalDateTime sharedAt) {
        userItem = copy;
        createdAt = sharedAt;
    }
}

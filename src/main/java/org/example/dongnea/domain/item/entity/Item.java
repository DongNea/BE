package org.example.dongnea.domain.item.entity;

import jakarta.persistence.*;
import org.example.dongnea.domain.Store.entity.Store;
import org.example.dongnea.domain.user.entity.User;
import java.time.LocalDateTime;

@Entity
@lombok.Getter
@Table(name = "items")
public class Item {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public enum Category { FURNITURE, PROP, RUG, WALL_DECOR }
    public enum Type { SIGNATURE, CUSTOM }
    public enum Status { PENDING, ACTIVE, FAILED, INACTIVE }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "store_id")
    private Store store;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creator_id")
    private User creator;

    @Column(nullable = false, length = 100)
    private String name;
    @Column(columnDefinition = "text")
    private String description;
    @Column(length = 2048)
    private String imageUrl;
    @Enumerated(EnumType.STRING)
    private Category category;
    @Enumerated(EnumType.STRING)
    private Type itemType;
    @Enumerated(EnumType.STRING)
    private Status status;
    private LocalDateTime createdAt;
}

package org.example.dongnea.domain.item.entity;

import jakarta.persistence.*;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.user.entity.User;
import java.time.LocalDateTime;

@Entity
@lombok.Getter
@Table(name = "items", uniqueConstraints = @UniqueConstraint(name = "uk_signature_slot",
        columnNames = {"store_id", "signature_slot"}))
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

    @Column(name = "gacha_shared", nullable = false, columnDefinition = "boolean default false")
    private boolean gachaShared;

    public static Item custom(User creator, String name, String description, String imageUrl,
                              Category category, boolean shared, LocalDateTime now) {
        Item item = new Item();
        item.creator = creator;
        item.name = name;
        item.description = description;
        item.imageUrl = imageUrl;
        item.category = category;
        item.itemType = Type.CUSTOM;
        item.status = Status.ACTIVE;
        item.gachaShared = shared;
        item.createdAt = now;
        return item;
    }

    @Column(name = "signature_slot")
    private Integer signatureSlot;

    public void assignSlot(int slot) {
        if (slot < 1 || slot > 5 || signatureSlot != null) throw new IllegalArgumentException();
        signatureSlot = slot;
    }

    public static Item signature(Store store, int slot, String label, Category category, String url, LocalDateTime now) {
        Item item = new Item();
        item.store = store;
        item.assignSlot(slot);
        String name = store.getName();
        item.name = name.substring(0, Math.min(name.length(), 90)) + " " + label;
        item.description = name + " 방문 기념 " + label;
        item.imageUrl = url;
        item.category = category;
        item.itemType = Type.SIGNATURE;
        item.status = Status.ACTIVE;
        item.createdAt = now;
        return item;
    }
}

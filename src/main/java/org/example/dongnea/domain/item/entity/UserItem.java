package org.example.dongnea.domain.item.entity;

import jakarta.persistence.*;
import org.example.dongnea.domain.receipt.entity.Receipt;
import org.example.dongnea.domain.user.entity.User;
import java.time.LocalDateTime;

@Entity
@lombok.Getter
@Table(name = "user_items", indexes = @Index(columnList = "user_id,item_id,acquired_at"))
public class UserItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public enum AcquisitionType { RECEIPT, GACHA, CUSTOM_GENERATION, DEFAULT }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id")
    private Item item;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receipt_id")
    private Receipt receipt;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "gacha_record_id", unique = true)
    private org.example.dongnea.domain.gacha.GachaRecord gachaRecord;
    @Enumerated(EnumType.STRING)
    private AcquisitionType acquisitionType;
    @Column(nullable = false)
    private LocalDateTime acquiredAt;

    public static UserItem fromCustom(Item item, LocalDateTime now) {
        UserItem copy = new UserItem();
        copy.user = item.getCreator();
        copy.item = item;
        copy.acquisitionType = AcquisitionType.CUSTOM_GENERATION;
        copy.acquiredAt = now;
        return copy;
    }

    public static UserItem fromReceipt(Receipt receipt, Item item, LocalDateTime now) {
        UserItem copy = new UserItem();
        copy.user = receipt.getUser();
        copy.item = item;
        copy.receipt = receipt;
        copy.acquisitionType = AcquisitionType.RECEIPT;
        copy.acquiredAt = now;
        return copy;
    }

    public static UserItem fromDraw(org.example.dongnea.domain.gacha.GachaRecord draw) {
        UserItem copy = new UserItem();
        copy.user = draw.getUser();
        copy.item = draw.getItem();
        copy.acquisitionType = AcquisitionType.GACHA;
        copy.gachaRecord = draw;
        copy.acquiredAt = draw.getCreatedAt();
        return copy;
    }
}

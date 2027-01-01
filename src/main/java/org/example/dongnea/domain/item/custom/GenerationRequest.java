package org.example.dongnea.domain.item.custom;

import jakarta.persistence.*;
import org.example.dongnea.domain.user.entity.User;
import java.time.LocalDateTime;
import static org.example.dongnea.domain.item.custom.CustomDtos.*;

@Entity
@Table(name = "item_generation_requests",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id","request_key"}),
        indexes = @Index(columnList = "status,updated_at"))
class GenerationRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    User user;
    @Column(name = "request_key", length = 36, nullable = false)
    String key;
    @Column(columnDefinition = "TEXT", nullable = false)
    String orderJson;
    @Enumerated(EnumType.STRING)
    Status status = Status.PENDING;
    @Column(length = 2048)
    String previewImageUrl;
    String name;
    String description;
    int regenerationCount;
    int attempt;
    boolean lastGenerationFailed;
    boolean shareInGacha;
    Long itemId;
    Long userItemId;
    @Column(name = "updated_at")
    LocalDateTime updatedAt;
    LocalDateTime createdAt;

    protected GenerationRequest() {}

    GenerationRequest(User user, Order order, String json, LocalDateTime now) {
        this.user = user;
        key = order.requestId().toString();
        name = order.furnitureType().strip();
        description = order.tags();
        orderJson = json;
        createdAt = updatedAt = now;
    }

    Result result(User owner) {
        return new Result(key, status, name, description, previewImageUrl, owner.getTicketBalance(),
                status == Status.FAILED ? 0 : CustomItemService.COST, regenerationCount,
                lastGenerationFailed, itemId, userItemId, shareInGacha);
    }
}

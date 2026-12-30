package org.example.dongnea.domain.gacha;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import org.example.dongnea.domain.item.entity.Item;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class GachaDtos {
    private GachaDtos() {}

    public record DrawRequest(@Min(1) @Max(1) @Schema(example = "1") long gachaId,
                              @Schema(description = "재시도 시 동일한 UUID 전송. 생략 시 매번 새 뽑기") UUID requestId) {}

    public record Prize(long itemId, String name, String imageUrl, String description, Item.Category category) {
        static Prize of(Item item) {
            return new Prize(item.getId(), item.getName(), item.getImageUrl(), item.getDescription(), item.getCategory());
        }
    }

    public record Machine(long gachaId, String name, int ticketCost, boolean canDraw,
                          @Schema(description = "아이템 한 종류당 획득 확률(%)") double probabilityPercent,
                          List<Prize> items) {}

    public record Catalog(int ticketBalance, List<Machine> gachas) {}

    public record DrawResult(long drawId, String requestId, long gachaId, long userItemId, Prize item,
                             boolean isNew, int ticketCost, int balanceBefore, int balanceAfter,
                             LocalDateTime drawnAt) {}
}

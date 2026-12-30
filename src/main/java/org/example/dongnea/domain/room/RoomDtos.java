package org.example.dongnea.domain.room;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.example.dongnea.domain.item.entity.Item;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class RoomDtos {
    private RoomDtos() {}

    public enum Sort { LATEST, OLDEST }

    public record Position(
            @Schema(description = "아이템 종류 ID가 아닌 보유 개체 ID") @Positive long userItemId,
            @NotNull @Digits(integer = 6, fraction = 4) BigDecimal positionX,
            @NotNull @Digits(integer = 6, fraction = 4) BigDecimal positionY,
            @Schema(description = "회전 각도(도)", defaultValue = "0") Integer rotation,
            @NotNull @Positive @Digits(integer = 6, fraction = 4) BigDecimal scale,
            Integer zIndex, Boolean flipped) {
        public Position {
            rotation = rotation == null ? 0 : rotation;
            zIndex = zIndex == null ? 0 : zIndex;
            flipped = Boolean.TRUE.equals(flipped);
        }
    }

    public record Layout(
            @Schema(description = "생략 시 기존 방 이름 유지") @Size(max = 100) String name,
            @Schema(description = "전체 배치. 빈 배열로 모두 제거") @NotNull List<@NotNull @Valid Position> items) {}

    public record PresetName(@NotBlank @Size(max = 100) String name) {}

    public record Furniture(long itemId, String name, String imageUrl, Item.Category category,
                            Item.Type itemType) {}

    public record Owned(Furniture item, int ownedCount, int placedCount,
                        @Schema(description = "추가 배치 가능한 보유 개체 ID") List<Long> availableUserItemIds,
                        List<Long> placedUserItemIds) {}

    public record Placed(Furniture item, Position position) {}

    public record MyRoom(long roomId, String name, String nickname, String profileImageUrl,
                         int ticketBalance, long visitCount, Long activePresetId, List<Placed> items) {}

    public record PresetView(long presetId, int slotNumber, String name, boolean active,
                             LocalDateTime savedAt, List<Placed> items) {}

    public record Presets(int maxCount, List<PresetView> presets) {}

    public record ShareLink(boolean enabled, String shareUrl) {}

    public record PublicItem(Furniture item, BigDecimal positionX, BigDecimal positionY,
                             int rotation, BigDecimal scale, int zIndex, boolean flipped) {}

    public record SharedRoom(String name, String nickname, String profileImageUrl,
                             @Schema(description = "공유 링크 누적 조회 수") long visitCount,
                             List<PublicItem> items) {}
}

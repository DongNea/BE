package org.example.dongnea.domain.item.custom;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import org.example.dongnea.domain.item.entity.Item;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class CustomDtos {
    private CustomDtos() {}

    public enum Material { 우드, 라탄, 벨벳, 패브릭, 대리석, 플라스틱, 가죽, 금속, 유리, 세라믹, 석재, 자개 }
    public enum Mood { 아늑한, 아기자기한, 청량한, 싱그러운, 차분한, 심플한, 모던한, 우아한, 빈티지한, 앤틱한, 클래식한, 몽환적인, 키치한 }
    public enum Theme { 크리스마스, 할로윈, 설날, 생일, 놀이공원, 서커스, 우주, Y2K, 사이버펑크, 판타지, 트로피컬, 디저트, 동화 }
    public enum Status { PENDING, GENERATING, PREVIEW, CONFIRMED, FAILED }

    public record Order(
            @Schema(description = "주문마다 새 UUID. 동일 요청 재전송 시 같은 주문 반환") @NotNull UUID requestId,
            @NotNull @Pattern(regexp = "#[0-9a-fA-F]{6}") @Schema(example = "#845C42") String color,
            @Schema(example = "서랍이 있는 원목 책상") @NotBlank @Size(max = 80) String furnitureType,
            @Schema(description = "생략 시 FURNITURE") Item.Category category,
            @NotNull Material material,
            @NotEmpty Set<@NotNull Mood> moods,
            Theme theme) {
        public Order {
            if (category == null) category = Item.Category.FURNITURE;
        }

        String tags() {
            var tags = new java.util.ArrayList<String>();
            tags.add(material.name());
            moods.stream().sorted().map(Enum::name).forEach(tags::add);
            if (theme != null) tags.add(theme.name());
            return String.join(", ", tags);
        }
    }

    public record Confirm(@Schema(description = "가챠 출현 허용. 생략 시 비공개") Boolean shareInGacha,
                          @Size(max = 100) String name) {}

    public record Result(String requestId, Status status, String name, String description,
                         String imageUrl, int ticketBalance, int ticketsSpent,
                         int regenerationCount, boolean lastGenerationFailed,
                         Long itemId, Long userItemId, boolean shareInGacha) {}

    public record Options(int ticketCost, int maxRegenerations, int ticketBalance, List<Material> materials,
                          List<Mood> moods, List<Theme> themes) {}
}

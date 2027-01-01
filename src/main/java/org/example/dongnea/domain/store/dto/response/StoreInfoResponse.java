package org.example.dongnea.domain.store.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.store.enums.StoreCategory;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record StoreInfoResponse(
        Long storeId,
        String name,
        @Schema(description = "해당하는 카테고리가 없으면 null")
        StoreCategory category,
        String address,
        BigDecimal latitude,
        BigDecimal longitude,
        @Schema(description = "영업 시간. 저장된 정보가 없으면 null")
        Map<String, Object> openingHours,
        @Schema(description = "매장 사진. 없으면 빈 배열")
        List<String> imageUrls,
        @Schema(description = "매장 아이콘. 아직 아무도 방문하지 않았으면 null")
        String iconUrl,
        @Schema(description = "내가 방문해서 아이템을 얻은 매장인지 여부")
        boolean visited
) {
    public static StoreInfoResponse of(Store store, boolean visited) {
        return new StoreInfoResponse(store.getId(), store.getName(), store.getCategory(), store.getAddress(),
                store.getLatitude(), store.getLongitude(), store.getOpeningHours(),
                store.getImageUrls() == null ? List.of() : store.getImageUrls(), store.getIconUrl(), visited);
    }
}

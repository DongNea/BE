package org.example.dongnea.domain.store.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.store.enums.StoreCategory;

import java.math.BigDecimal;

public record NearbyStoreResponse(
        Long storeId,
        String name,
        @Schema(description = "해당하는 카테고리가 없으면 null")
        StoreCategory category,
        BigDecimal latitude,
        BigDecimal longitude,
        @Schema(description = "매장 아이콘 이미지 주소")
        String iconUrl,
        @Schema(description = "true 내가 방문해서 아이템을 얻은 매장, false 다른 사용자만 방문한 매장(최초 방문 표시)")
        boolean visited,
        @Schema(description = "현재 위치에서의 직선 거리(m)")
        int distance
) {
    public static NearbyStoreResponse of(Store store, boolean visited, double distance) {
        return new NearbyStoreResponse(store.getId(), store.getName(), store.getCategory(),
                store.getLatitude(), store.getLongitude(), store.getIconUrl(), visited, (int) Math.round(distance));
    }
}

package org.example.dongnea.domain.store.client;

import org.example.dongnea.domain.store.enums.StoreCategory;

import java.math.BigDecimal;

// category는 카카오맵 카테고리가 없거나 StoreCategory에 없는 업종이면 null
public record KakaoPlace(
        String id,
        String name,
        StoreCategory category,
        String address,
        BigDecimal latitude,
        BigDecimal longitude
) {
}

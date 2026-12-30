package org.example.dongnea.domain.Store.client;

import org.example.dongnea.domain.Store.enums.StoreCategory;

import java.math.BigDecimal;

// category는 서비스 대상이 아닌 업종이면 null
public record KakaoPlace(
        String id,
        String name,
        StoreCategory category,
        String address,
        BigDecimal latitude,
        BigDecimal longitude
) {
}

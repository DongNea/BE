package org.example.dongnea.domain.store.client;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.domain.store.enums.StoreCategory;

import java.util.Arrays;

// 카카오맵 카테고리 중 일일 퀘스트에 사용하는 것. 편의점(CS2)은 제외
@Getter
@RequiredArgsConstructor
public enum KakaoCategory {

    RESTAURANT("FD6", StoreCategory.RESTAURANT),
    CAFE("CE7", StoreCategory.CAFE),
    CULTURE("CT1", StoreCategory.CULTURE),
    ATTRACTION("AT4", StoreCategory.ATTRACTION),
    MART("MT1", null);      // 대형마트. StoreCategory에는 없음

    private final String code;
    private final StoreCategory storeCategory;

    // 해당하는 StoreCategory가 없으면 null
    static StoreCategory toStoreCategory(String code) {
        return Arrays.stream(values())
                .filter(category -> category.code.equals(code))
                .findFirst()
                .map(KakaoCategory::getStoreCategory)
                .orElse(null);
    }
}

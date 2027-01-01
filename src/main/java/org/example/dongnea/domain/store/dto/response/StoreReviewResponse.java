package org.example.dongnea.domain.store.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record StoreReviewResponse(
        Long storeId,
        @Schema(description = "방문자 리뷰 수")
        int reviewCount,
        @Schema(description = "선택한 사람이 많은 순. 선택된 적 없는 키워드는 제외")
        List<KeywordCount> keywords
) {
    public record KeywordCount(String keyword, long count) {
    }
}

package org.example.dongnea.domain.exploration.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import org.example.dongnea.domain.store.enums.StoreCategory;

import java.time.LocalDate;
import java.util.List;

public record ExplorationStoreResponse(
        Long storeId,
        String name,
        @Schema(description = "해당하는 카테고리가 없으면 null")
        StoreCategory category,
        String address,
        @Schema(description = "매장 전체 리뷰에서 많이 선택된 키워드 최대 3개")
        List<String> reviewKeywords,
        @Schema(description = "이 매장에서 내가 얻은 아이템. 먼저 얻은 순이며 없으면 빈 배열")
        List<AcquiredItem> items,
        @Schema(description = "지금까지 인증한 영수증 수")
        int visitCount,
        LocalDate firstVisitedDate,
        LocalDate lastVisitedDate,
        @Schema(description = "자랑하기(리뷰 작성)에 보낼 영수증 ID. 리뷰를 쓰지 않은 영수증이 없으면 null")
        Long reviewableReceiptId
) {
    public record AcquiredItem(
            Long itemId,
            String name,
            String imageUrl,
            @Schema(description = "첫 획득 날짜")
            LocalDate firstAcquiredDate,
            @Schema(description = "내 방에 배치할 때 사용하는 보유 개체 ID. 중복 획득했으면 여러 개")
            List<Long> userItemIds
    ) {
    }
}

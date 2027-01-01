package org.example.dongnea.domain.exploration.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.store.enums.StoreCategory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ExplorationMapResponse(
        LocalDate from,
        LocalDate to,
        @Schema(description = "기간 안에 방문한 매장. 많이 방문한 순")
        List<VisitedStore> stores,
        @Schema(description = "경로 선. 두 매장의 좌표를 이으면 됨")
        List<Line> lines,
        @Schema(description = "지도 설정. 수정한 적이 없으면 기본값")
        ExplorationSettingResponse settings
) {
    public record VisitedStore(
            Long storeId,
            String name,
            @Schema(description = "해당하는 카테고리가 없으면 null")
            StoreCategory category,
            String address,
            BigDecimal latitude,
            BigDecimal longitude,
            @Schema(description = "기간 안에 인증한 영수증 수. 클수록 도형을 크게 표시")
            int visitCount,
            @Schema(description = "기간 안에서 가장 최근에 방문한 날짜. 도형에 표시할 날짜")
            LocalDate lastVisitedDate
    ) {
        public static VisitedStore of(Store store, int visitCount, LocalDate lastVisitedDate) {
            return new VisitedStore(store.getId(), store.getName(), store.getCategory(), store.getAddress(),
                    store.getLatitude(), store.getLongitude(), visitCount, lastVisitedDate);
        }
    }

    public record Line(Long fromStoreId, Long toStoreId) {
    }
}

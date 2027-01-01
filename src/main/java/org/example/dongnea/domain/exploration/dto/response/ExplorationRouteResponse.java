package org.example.dongnea.domain.exploration.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import org.example.dongnea.domain.receipt.entity.Receipt;
import org.example.dongnea.domain.store.entity.Store;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record ExplorationRouteResponse(
        LocalDate from,
        LocalDate to,
        @Schema(description = "선을 따라 움직일 프로필 이미지. 기본 프로필이면 null")
        String profileImageUrl,
        @Schema(description = "방문한 시간 순. 같은 매장을 여러 번 방문했으면 여러 번 들어 있음")
        List<Visit> visits
) {
    public record Visit(
            Long receiptId,
            Long storeId,
            String storeName,
            BigDecimal latitude,
            BigDecimal longitude,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
            LocalDateTime visitedAt
    ) {
        public static Visit from(Receipt receipt) {
            Store store = receipt.getStore();
            return new Visit(receipt.getId(), store.getId(), store.getName(),
                    store.getLatitude(), store.getLongitude(), receipt.getPurchasedAt());
        }
    }
}

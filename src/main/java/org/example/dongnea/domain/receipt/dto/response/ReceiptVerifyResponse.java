package org.example.dongnea.domain.receipt.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import org.example.dongnea.domain.Store.entity.Store;
import org.example.dongnea.domain.Store.enums.StoreCategory;
import org.example.dongnea.domain.receipt.entity.Receipt;

import java.time.LocalDateTime;

public record ReceiptVerifyResponse(
        Long receiptId,
        int amount,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime purchasedAt,
        StoreInfo store
) {
    public record StoreInfo(
            Long storeId,
            String name,
            StoreCategory category,
            String address,
            String iconUrl,     // 아직 아이콘이 없는 매장이면 null
            boolean isNewStore
    ) {
    }

    public static ReceiptVerifyResponse of(Receipt receipt, Store store, boolean isNewStore) {
        return new ReceiptVerifyResponse(
                receipt.getId(),
                receipt.getAmount(),
                receipt.getPurchasedAt(),
                new StoreInfo(store.getId(), store.getName(), store.getCategory(),
                        store.getAddress(), store.getIconUrl(), isNewStore)
        );
    }
}

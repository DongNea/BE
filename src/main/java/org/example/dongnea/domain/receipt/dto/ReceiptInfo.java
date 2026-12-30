package org.example.dongnea.domain.receipt.dto;

import java.time.LocalDateTime;

// 영수증에서 추출한 정보. 승인번호와 거래번호는 영수증에 없으면 null
public record ReceiptInfo(
        String businessNumber,
        String storeName,
        String storeAddress,
        LocalDateTime purchasedAt,
        int amount,
        String approvalNumber,
        String transactionNumber
) {
}

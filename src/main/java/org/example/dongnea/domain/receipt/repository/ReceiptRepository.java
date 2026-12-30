package org.example.dongnea.domain.receipt.repository;

import org.example.dongnea.domain.receipt.entity.Receipt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface ReceiptRepository extends JpaRepository<Receipt, Long> {
    boolean existsByBusinessNumberAndPurchasedAtAndAmount(
            String businessNumber, LocalDateTime purchasedAt, int amount);

    // start 이상 end 미만
    boolean existsByBusinessNumberAndApprovalNumberAndPurchasedAtGreaterThanEqualAndPurchasedAtLessThan(
            String businessNumber, String approvalNumber, LocalDateTime start, LocalDateTime end);
}

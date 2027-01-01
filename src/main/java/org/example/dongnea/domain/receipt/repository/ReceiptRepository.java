package org.example.dongnea.domain.receipt.repository;

import org.example.dongnea.domain.receipt.entity.Receipt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ReceiptRepository extends JpaRepository<Receipt, Long> {
    boolean existsByBusinessNumberAndPurchasedAtAndAmount(
            String businessNumber, LocalDateTime purchasedAt, int amount);

    // start 이상 end 미만
    boolean existsByBusinessNumberAndApprovalNumberAndPurchasedAtGreaterThanEqualAndPurchasedAtLessThan(
            String businessNumber, String approvalNumber, LocalDateTime start, LocalDateTime end);

    // 인증한 영수증마다 매장 주소를 하나씩 조회
    @Query("select r.store.address from Receipt r where r.user.id = :userId")
    List<String> findStoreAddresses(@Param("userId") Long userId);

    // start 이상 end 미만에 결제한 영수증
    @Query("select r from Receipt r join fetch r.store "
            + "where r.user.id = :userId and r.purchasedAt >= :start and r.purchasedAt < :end")
    List<Receipt> findAllWithStore(@Param("userId") Long userId,
                                   @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}

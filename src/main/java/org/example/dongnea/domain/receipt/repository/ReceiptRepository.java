package org.example.dongnea.domain.receipt.repository;

import org.example.dongnea.domain.store.entity.Store;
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

    // start 이상 end 미만에 결제한 영수증을 인증한 매장
    @Query("select s from Store s where s.id in (select r.store.id from Receipt r "
            + "where r.user.id = :userId and r.purchasedAt >= :start and r.purchasedAt < :end) order by s.id")
    List<Store> findVisitedStores(@Param("userId") Long userId,
                                  @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}

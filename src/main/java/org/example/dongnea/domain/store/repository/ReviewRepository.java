package org.example.dongnea.domain.store.repository;

import org.example.dongnea.domain.store.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByReceiptId(Long receiptId);

    @Query("select v from Review v where v.receipt.store.id = :storeId")
    List<Review> findAllByStoreId(@Param("storeId") Long storeId);
}

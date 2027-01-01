package org.example.dongnea.domain.exploration.service;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.response.ErrorCode;
import org.example.dongnea.domain.exploration.dto.response.ExplorationStoreResponse;
import org.example.dongnea.domain.exploration.dto.response.ExplorationStoreResponse.AcquiredItem;
import org.example.dongnea.domain.item.entity.Item;
import org.example.dongnea.domain.item.entity.UserItem;
import org.example.dongnea.domain.receipt.entity.Receipt;
import org.example.dongnea.domain.store.dto.response.StoreReviewResponse.KeywordCount;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.store.service.ReviewService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;

// 탐험 지도에서 도형을 눌렀을 때 보여줄 매장 정보
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExplorationStoreService {

    private static final int KEYWORD_COUNT = 3;

    private final ReviewService reviewService;
    private final EntityManager em;

    public ExplorationStoreResponse get(Long userId, Long storeId) {
        List<Receipt> receipts = em.createQuery("""
                        select r from Receipt r join fetch r.store
                        where r.user.id = :userId and r.store.id = :storeId
                        order by r.purchasedAt, r.id
                        """, Receipt.class)
                .setParameter("userId", userId).setParameter("storeId", storeId).getResultList();
        if (receipts.isEmpty()) {
            throw new CustomException(ErrorCode.NOT_FOUND, "방문한 기록이 없는 매장입니다.");
        }

        Store store = receipts.get(0).getStore();
        List<String> keywords = reviewService.getStoreReviews(storeId).keywords().stream()
                .limit(KEYWORD_COUNT).map(KeywordCount::keyword).toList();
        return new ExplorationStoreResponse(
                store.getId(), store.getName(), store.getCategory(), store.getAddress(), keywords,
                findItems(userId, storeId),
                receipts.size(),
                receipts.get(0).getPurchasedAt().toLocalDate(),
                receipts.get(receipts.size() - 1).getPurchasedAt().toLocalDate(),
                findReviewableReceiptId(userId, storeId));
    }

    private List<AcquiredItem> findItems(Long userId, Long storeId) {
        return em.createQuery("""
                        select u from UserItem u join fetch u.item i
                        where u.user.id = :userId and i.store.id = :storeId and i.status = :active
                        order by u.acquiredAt, u.id
                        """, UserItem.class)
                .setParameter("userId", userId).setParameter("storeId", storeId)
                .setParameter("active", Item.Status.ACTIVE).getResultList().stream()
                .collect(Collectors.groupingBy(u -> u.getItem().getId(), LinkedHashMap::new, Collectors.toList()))
                .values().stream()
                .map(copies -> {
                    Item item = copies.get(0).getItem();
                    return new AcquiredItem(item.getId(), item.getName(), item.getImageUrl(),
                            copies.get(0).getAcquiredAt().toLocalDate(),
                            copies.stream().map(UserItem::getId).toList());
                })
                .toList();
    }

    // 리뷰를 쓰지 않은 가장 최근 영수증
    private Long findReviewableReceiptId(Long userId, Long storeId) {
        return em.createQuery("""
                        select r.id from Receipt r
                        where r.user.id = :userId and r.store.id = :storeId
                        and not exists (select 1 from Review v where v.receipt = r)
                        order by r.purchasedAt desc, r.id desc
                        """, Long.class)
                .setParameter("userId", userId).setParameter("storeId", storeId)
                .setMaxResults(1).getResultList().stream().findFirst().orElse(null);
    }
}

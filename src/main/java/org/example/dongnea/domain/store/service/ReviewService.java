package org.example.dongnea.domain.store.service;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.broadcast.Broadcast;
import org.example.dongnea.domain.item.entity.UserItem;
import org.example.dongnea.domain.receipt.entity.Receipt;
import org.example.dongnea.domain.receipt.repository.ReceiptRepository;
import org.example.dongnea.domain.store.dto.request.ReviewCreateRequest;
import org.example.dongnea.domain.store.dto.response.ReviewCreateResponse;
import org.example.dongnea.domain.store.dto.response.StoreReviewResponse;
import org.example.dongnea.domain.store.dto.response.StoreReviewResponse.KeywordCount;
import org.example.dongnea.domain.store.entity.Review;
import org.example.dongnea.domain.store.enums.ReviewKeyword;
import org.example.dongnea.domain.store.exception.ReviewErrorCode;
import org.example.dongnea.domain.store.exception.StoreErrorCode;
import org.example.dongnea.domain.store.repository.ReviewRepository;
import org.example.dongnea.domain.store.repository.StoreRepository;
import org.example.dongnea.domain.user.exception.AuthErrorCode;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final StoreRepository storeRepository;
    private final ReceiptRepository receiptRepository;
    private final UserRepository userRepository;
    private final EntityManager em;
    private final Clock clock;

    public StoreReviewResponse getStoreReviews(Long storeId) {
        if (!storeRepository.existsById(storeId)) {
            throw new CustomException(StoreErrorCode.STORE_NOT_FOUND);
        }

        List<Review> reviews = reviewRepository.findAllByStoreId(storeId);
        List<KeywordCount> keywords = reviews.stream()
                .flatMap(review -> review.getKeywords().stream())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                .entrySet().stream()
                .map(entry -> new KeywordCount(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingLong(KeywordCount::count).reversed()
                        .thenComparing(KeywordCount::keyword))
                .toList();
        return new StoreReviewResponse(storeId, reviews.size(), keywords);
    }

    // 리뷰를 저장하고, 영수증으로 얻은 아이템을 확성기에 공유
    @Transactional
    public ReviewCreateResponse create(Long userId, ReviewCreateRequest request) {
        List<String> keywords = request.keywords().stream().distinct().toList();
        if (!keywords.stream().allMatch(ReviewKeyword::contains)) {
            throw new CustomException(ReviewErrorCode.INVALID_KEYWORD);
        }

        // 버튼을 연달아 눌러도 리뷰가 두 번 저장되지 않도록 먼저 잠금
        userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new CustomException(AuthErrorCode.USER_NOT_FOUND));
        Receipt receipt = receiptRepository.findById(request.receiptId())
                .filter(found -> found.getUser().getId().equals(userId))
                .orElseThrow(() -> new CustomException(ReviewErrorCode.RECEIPT_NOT_FOUND));
        if (reviewRepository.existsByReceiptId(receipt.getId())) {
            throw new CustomException(ReviewErrorCode.ALREADY_REVIEWED);
        }

        Review review = reviewRepository.save(Review.create(receipt, keywords));
        return new ReviewCreateResponse(
                review.getId(), receipt.getStore().getId(), keywords, broadcast(userId, receipt.getId()));
    }

    // 영수증으로 얻은 아이템이 없거나 이미 공유했으면 null
    private Long broadcast(Long userId, Long receiptId) {
        return em.createQuery("""
                        select u from UserItem u
                        where u.receipt.id = :receiptId and u.user.id = :userId
                        and not exists (select 1 from Broadcast b where b.userItem = u)
                        order by u.id
                        """, UserItem.class)
                .setParameter("receiptId", receiptId).setParameter("userId", userId)
                .setMaxResults(1).getResultList().stream().findFirst()
                .map(item -> {
                    Broadcast broadcast = new Broadcast(item, LocalDateTime.now(clock));
                    em.persist(broadcast);
                    return broadcast.getId();
                })
                .orElse(null);
    }
}

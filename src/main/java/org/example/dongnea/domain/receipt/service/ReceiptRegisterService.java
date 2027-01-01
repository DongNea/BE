package org.example.dongnea.domain.receipt.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.store.client.KakaoPlace;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.store.repository.StoreRepository;
import org.example.dongnea.domain.dailyQuest.entity.DailyQuest;
import org.example.dongnea.domain.dailyQuest.service.DailyQuestService;
import org.example.dongnea.domain.receipt.dto.ReceiptInfo;
import org.example.dongnea.domain.receipt.dto.response.ReceiptVerifyResponse;
import org.example.dongnea.domain.receipt.entity.Receipt;
import org.example.dongnea.domain.item.signature.SignatureService;
import org.example.dongnea.domain.receipt.exception.ReceiptErrorCode;
import org.example.dongnea.domain.receipt.repository.ReceiptRepository;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.exception.AuthErrorCode;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

// 영수증 인증에서 DB를 쓰는 부분. 외부 API 호출이 트랜잭션에 묶이지 않도록 분리
@Service
@RequiredArgsConstructor
public class ReceiptRegisterService {

    private final ReceiptRepository receiptRepository;
    private final StoreRepository storeRepository;
    private final UserRepository userRepository;
    private final DailyQuestService dailyQuestService;
    private final SignatureService signatures;
    private final Clock clock;

    @Transactional(readOnly = true)
    public void validateNotDuplicate(ReceiptInfo info) {
        boolean duplicate = receiptRepository.existsByBusinessNumberAndPurchasedAtAndAmount(
                info.businessNumber(), info.purchasedAt(), info.amount());

        // OCR이 결제 시각을 다르게 읽더라도 승인번호로 한 번 더 확인
        if (!duplicate && info.approvalNumber() != null) {
            LocalDate date = info.purchasedAt().toLocalDate();
            duplicate = receiptRepository
                    .existsByBusinessNumberAndApprovalNumberAndPurchasedAtGreaterThanEqualAndPurchasedAtLessThan(
                            info.businessNumber(), info.approvalNumber(),
                            date.atStartOfDay(), date.plusDays(1).atStartOfDay());
        }

        if (duplicate) {
            throw new CustomException(ReceiptErrorCode.DUPLICATE_RECEIPT);
        }
    }

    @Transactional(timeout = 15)
    public ReceiptVerifyResponse register(Long userId, ReceiptInfo info, KakaoPlace place, String imageUrl,
                                          SignatureService.Draft draft, Instant deadline) {
        // 퀘스트 완료 수와 티켓이 동시 요청으로 어긋나지 않도록 먼저 잠금
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new CustomException(AuthErrorCode.USER_NOT_FOUND));

        // 외부 API를 호출하는 동안 같은 영수증이 저장됐을 수 있어 다시 확인
        validateNotDuplicate(info);

        Optional<Store> savedStore = storeRepository.findByExternalPlaceId(place.id());
        // 같은 매장의 첫 보상 생성 시 영수증 FK 삽입 전에 매장 잠금을 확보한다.
        Store store = savedStore.map(s -> storeRepository.findLockedById(s.getId()).orElseThrow())
                .orElseGet(() -> storeRepository.save(Store.create(
                place.id(), place.name(), place.category(), place.address(),
                place.latitude(), place.longitude(), null, null)));

        requireTime(deadline);
        Receipt receipt = receiptRepository.save(Receipt.create(
                user, store, imageUrl, info.amount(), info.purchasedAt(),
                info.businessNumber(), info.approvalNumber(), info.transactionNumber()));

        // 오늘의 퀘스트 매장이면 완료 처리하고 티켓 지급
        DailyQuest completedQuest = dailyQuestService.completeByReceipt(user, receipt).orElse(null);

        var reward = signatures.grant(receipt, draft);
        requireTime(deadline);
        return ReceiptVerifyResponse.of(receipt, store, savedStore.isEmpty(), completedQuest, reward);
    }

    private void requireTime(Instant deadline) {
        if (!clock.instant().isBefore(deadline)) throw new CustomException(ReceiptErrorCode.VERIFY_TIMEOUT);
    }
}

package org.example.dongnea.domain.receipt.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.Store.client.KakaoPlace;
import org.example.dongnea.domain.Store.entity.Store;
import org.example.dongnea.domain.Store.repository.StoreRepository;
import org.example.dongnea.domain.receipt.dto.ReceiptInfo;
import org.example.dongnea.domain.receipt.dto.response.ReceiptVerifyResponse;
import org.example.dongnea.domain.receipt.entity.Receipt;
import org.example.dongnea.domain.receipt.exception.ReceiptErrorCode;
import org.example.dongnea.domain.receipt.repository.ReceiptRepository;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;

// 영수증 인증에서 DB를 쓰는 부분. 외부 API 호출이 트랜잭션에 묶이지 않도록 분리
@Service
@RequiredArgsConstructor
public class ReceiptRegisterService {

    private final ReceiptRepository receiptRepository;
    private final StoreRepository storeRepository;
    private final UserRepository userRepository;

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

    @Transactional
    public ReceiptVerifyResponse register(Long userId, ReceiptInfo info, KakaoPlace place, String imageUrl) {
        // 외부 API를 호출하는 동안 같은 영수증이 저장됐을 수 있어 다시 확인
        validateNotDuplicate(info);

        Optional<Store> savedStore = storeRepository.findByExternalPlaceId(place.id());
        Store store = savedStore.orElseGet(() -> storeRepository.save(Store.create(
                place.id(), place.name(), place.category(), place.address(),
                place.latitude(), place.longitude(), null, null)));

        Receipt receipt = receiptRepository.save(Receipt.create(
                userRepository.getReferenceById(userId), store, imageUrl, info.amount(), info.purchasedAt(),
                info.businessNumber(), info.approvalNumber(), info.transactionNumber()));

        return ReceiptVerifyResponse.of(receipt, store, savedStore.isEmpty());
    }
}

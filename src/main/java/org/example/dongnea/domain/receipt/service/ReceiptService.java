package org.example.dongnea.domain.receipt.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.s3.S3Uploader;
import org.example.dongnea.domain.item.signature.SignatureService;
import org.example.dongnea.domain.store.client.BusinessStatusClient;
import org.example.dongnea.domain.store.client.KakaoPlace;
import org.example.dongnea.domain.store.client.KakaoPlaceClient;
import org.example.dongnea.domain.store.exception.StoreErrorCode;
import org.example.dongnea.domain.receipt.dto.ReceiptInfo;
import org.example.dongnea.domain.receipt.util.ReceiptOcrClient;
import org.example.dongnea.domain.receipt.dto.response.ReceiptVerifyResponse;
import org.example.dongnea.domain.receipt.exception.ReceiptErrorCode;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReceiptService {

    private static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png");
    private static final String IMAGE_DIR = "receipts";

    private final ReceiptOcrClient receiptOcrClient;
    private final KakaoPlaceClient kakaoPlaceClient;
    private final BusinessStatusClient businessStatusClient;
    private final ReceiptRegisterService receiptRegisterService;
    private final S3Uploader s3Uploader;
    private final Clock clock;
    private final SignatureService signatures;
    private final ConcurrentHashMap<String, CountDownLatch> generating = new ConcurrentHashMap<>();
    private static final Duration REQUEST_LIMIT = Duration.ofSeconds(450);
    private static final long LOCK_WAIT_NANOS = TimeUnit.SECONDS.toNanos(10);

    public ReceiptVerifyResponse verify(Long userId, MultipartFile image) {
        Instant deadline = clock.instant().plus(REQUEST_LIMIT);
        // 1. 영수증 정보 추출
        ReceiptInfo info = receiptOcrClient.extract(readImage(image), image.getContentType());

        // 2. 오늘 영수증인지, 이미 사용한 영수증인지 확인
        LocalDate purchasedDate = info.purchasedAt().toLocalDate();
        LocalDate today = LocalDate.now(clock);
        if (!purchasedDate.equals(today)) {
            log.warn("오늘 영수증이 아님: 인식된 결제 일시={}, 오늘={}", info.purchasedAt(), today);
            // OCR이 날짜를 잘못 읽은 경우를 알 수 있도록 인식된 날짜를 함께 안내
            throw new CustomException(ReceiptErrorCode.NOT_TODAY_RECEIPT,
                    ReceiptErrorCode.NOT_TODAY_RECEIPT.getMessage() + " (인식된 결제일: " + purchasedDate + ")");
        }
        receiptRegisterService.validateNotDuplicate(info);

        // 3. 실제로 영업 중인 매장인지 확인
        requireTime(deadline);
        KakaoPlace place = verifyStore(info);

        // 4. 매장(처음 보는 곳이면)과 영수증 저장
        requireTime(deadline);
        String imageUrl = s3Uploader.upload(image, IMAGE_DIR);
        try {
            CountDownLatch lease = acquire(place.id(), deadline);
            try {
                requireTime(deadline);
                receiptRegisterService.validateNotDuplicate(info);
                var draft = signatures.prepare(userId, place, purchasedDate, deadline);
                boolean used = false;
                try {
                    var result = register(userId, info, place, imageUrl, draft, deadline);
                    used = draft != null && draft.url().equals(result.signatureReward().imageUrl());
                    return result;
                } finally {
                    if (draft != null && !used) s3Uploader.delete(draft.url());
                }
            } finally {
                generating.remove(place.id(), lease);
                lease.countDown();
            }
        } catch (RuntimeException e) {
            s3Uploader.delete(imageUrl);
            throw e;
        }
    }

    private void requireTime(Instant deadline) {
        if (!clock.instant().isBefore(deadline)) throw new CustomException(ReceiptErrorCode.VERIFY_TIMEOUT);
    }

    private CountDownLatch acquire(String placeId, Instant deadline) {
        long budget = Math.min(LOCK_WAIT_NANOS, Duration.between(clock.instant(), deadline).toNanos());
        long started = System.nanoTime();
        var lease = new CountDownLatch(1);
        try {
            while (System.nanoTime() - started < budget) {
                var current = generating.putIfAbsent(placeId, lease);
                if (current == null) return lease;
                if (!current.await(budget - (System.nanoTime() - started), TimeUnit.NANOSECONDS)) break;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw new CustomException(ReceiptErrorCode.VERIFY_TIMEOUT);
    }

    private KakaoPlace verifyStore(ReceiptInfo info) {
        KakaoPlace place = kakaoPlaceClient.findStore(info.storeAddress(), info.storeName())
                .orElseThrow(() -> new CustomException(StoreErrorCode.STORE_NOT_FOUND));

        switch (businessStatusClient.getStatus(info.businessNumber())) {
            case ACTIVE -> { }
            case CLOSED -> throw new CustomException(StoreErrorCode.STORE_CLOSED);
            case UNREGISTERED -> throw new CustomException(StoreErrorCode.UNREGISTERED_BUSINESS);
        }
        return place;
    }

    private ReceiptVerifyResponse register(Long userId, ReceiptInfo info, KakaoPlace place, String imageUrl,
                                           SignatureService.Draft draft, Instant deadline) {
        requireTime(deadline);
        try {
            return receiptRegisterService.register(userId, info, place, imageUrl, draft, deadline);
        } catch (DataIntegrityViolationException e) {
            // 동시 요청이 같은 매장이나 영수증을 먼저 저장한 경우.
            // 다시 실행하면 저장된 매장을 쓰거나 중복 영수증 에러가 남
            requireTime(deadline);
            return receiptRegisterService.register(userId, info, place, imageUrl, draft, deadline);
        }
    }

    private byte[] readImage(MultipartFile image) {
        if (image.isEmpty() || image.getContentType() == null || !IMAGE_TYPES.contains(image.getContentType())) {
            throw new CustomException(ReceiptErrorCode.INVALID_IMAGE);
        }
        try {
            return image.getBytes();
        } catch (IOException e) {
            throw new CustomException(ReceiptErrorCode.INVALID_IMAGE);
        }
    }
}

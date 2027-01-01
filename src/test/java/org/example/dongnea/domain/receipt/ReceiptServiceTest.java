package org.example.dongnea.domain.receipt;

import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.response.BaseCode;
import org.example.dongnea.common.s3.S3Uploader;
import org.example.dongnea.domain.store.client.BusinessStatus;
import org.example.dongnea.domain.store.client.BusinessStatusClient;
import org.example.dongnea.domain.store.client.KakaoPlace;
import org.example.dongnea.domain.store.client.KakaoPlaceClient;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.store.enums.StoreCategory;
import org.example.dongnea.domain.store.exception.StoreErrorCode;
import org.example.dongnea.domain.store.repository.StoreRepository;
import org.example.dongnea.domain.receipt.dto.ReceiptInfo;
import org.example.dongnea.domain.receipt.util.ReceiptOcrClient;
import org.example.dongnea.domain.receipt.dto.response.ReceiptVerifyResponse;
import org.example.dongnea.domain.receipt.exception.ReceiptErrorCode;
import org.example.dongnea.domain.receipt.repository.ReceiptRepository;
import org.example.dongnea.domain.receipt.service.ReceiptService;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@SpringBootTest
class ReceiptServiceTest {

    @MockitoBean ReceiptOcrClient ocrClient;
    @MockitoBean KakaoPlaceClient kakaoPlaceClient;
    @MockitoBean BusinessStatusClient businessStatusClient;
    @MockitoBean S3Uploader s3Uploader;
    @MockitoBean org.example.dongnea.domain.item.custom.CustomImageClient images;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Autowired ReceiptService receiptService;
    @Autowired ReceiptRepository receiptRepository;
    @Autowired StoreRepository storeRepository;
    @Autowired UserRepository userRepository;
    @Autowired Clock clock;

    private final MockMultipartFile image = new MockMultipartFile("image", "r.jpg", "image/jpeg", new byte[]{1});
    private Long userId;
    private LocalDateTime noon;

    @BeforeEach
    void setUp() {
        userId = userRepository.save(User.create("google-1", "a@example.com", "사용자")).getId();
        noon = LocalDate.now(clock).atTime(12, 0, 5);
        givenReceipt(noon, 5000, "11111111");
        givenPlace(StoreCategory.CAFE);
        given(businessStatusClient.getStatus(any())).willReturn(BusinessStatus.ACTIVE);
        given(s3Uploader.upload(any(), any())).willReturn("https://image");
        given(images.generateSignature(any(), any(), any())).willReturn(new byte[]{1});
        given(s3Uploader.uploadSignatureImage(any())).willReturn("https://signature.png");
    }

    @AfterEach
    void tearDown() {
        jdbc.update("delete from user_items");
        jdbc.update("delete from items");
        receiptRepository.deleteAll();
        storeRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void 처음_보는_매장이면_매장과_영수증을_저장한다() {
        ReceiptVerifyResponse response = receiptService.verify(userId, image);

        assertThat(response.store().isNewStore()).isTrue();
        assertThat(response.store().iconUrl()).isEqualTo("https://signature.png");
        assertThat(storeRepository.findByExternalPlaceId("place-1")).isPresent();
        assertThat(receiptRepository.findById(response.receiptId())).isPresent();
    }

    @Test
    void 카테고리가_없는_매장도_인증하고_저장한다() {
        givenPlace(null);

        ReceiptVerifyResponse response = receiptService.verify(userId, image);

        assertThat(response.store().category()).isNull();
        assertThat(storeRepository.findByExternalPlaceId("place-1").orElseThrow().getCategory()).isNull();
    }

    @Test
    void 등록된_매장이면_아이콘을_반환한다() {
        Store store = Store.create("place-1", "동네카페", StoreCategory.CAFE, "서울",
                BigDecimal.ONE, BigDecimal.ONE, null, null);
        ReflectionTestUtils.setField(store, "iconUrl", "https://icon");
        storeRepository.save(store);

        ReceiptVerifyResponse response = receiptService.verify(userId, image);

        assertThat(response.store().isNewStore()).isFalse();
        assertThat(response.store().iconUrl()).isEqualTo("https://icon");
        assertThat(storeRepository.count()).isEqualTo(1);
    }

    @Test
    void 중복_영수증은_매장_확인_전에_거부한다() {
        receiptService.verify(userId, image);
        clearInvocations(kakaoPlaceClient);

        assertError(ReceiptErrorCode.DUPLICATE_RECEIPT);

        // 결제 시각을 다르게 읽어도 승인번호가 같으면 중복
        givenReceipt(noon.withSecond(0), 5000, "11111111");
        assertError(ReceiptErrorCode.DUPLICATE_RECEIPT);
        verifyNoInteractions(kakaoPlaceClient);
    }

    @Test
    void 오늘_영수증이_아니면_거부한다() {
        givenReceipt(noon.minusDays(1), 5000, null);
        assertError(ReceiptErrorCode.NOT_TODAY_RECEIPT);
        givenReceipt(noon.plusDays(1), 5000, null);
        assertError(ReceiptErrorCode.NOT_TODAY_RECEIPT);
    }

    @Test
    void 매장_확인에_실패하면_아무것도_저장하지_않는다() {
        given(businessStatusClient.getStatus(any())).willReturn(BusinessStatus.CLOSED);
        assertError(StoreErrorCode.STORE_CLOSED);

        given(businessStatusClient.getStatus(any())).willReturn(BusinessStatus.UNREGISTERED);
        assertError(StoreErrorCode.UNREGISTERED_BUSINESS);

        given(kakaoPlaceClient.findStore(any(), any())).willReturn(Optional.empty());
        assertError(StoreErrorCode.STORE_NOT_FOUND);

        assertThat(storeRepository.count()).isZero();
        assertThat(receiptRepository.count()).isZero();
        verify(s3Uploader, never()).upload(any(), any());
    }

    @Test
    void 이미지가_아니면_거부한다() {
        MockMultipartFile text = new MockMultipartFile("image", "r.txt", "text/plain", new byte[]{1});
        assertThatThrownBy(() -> receiptService.verify(userId, text))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ReceiptErrorCode.INVALID_IMAGE));
    }

    @Test
    void 같은_영수증을_동시에_올리면_하나만_저장된다() throws Exception {
        // 두 요청 모두 첫 중복 검사를 통과한 뒤 저장 단계로 가게 함
        CyclicBarrier barrier = new CyclicBarrier(2);
        given(s3Uploader.upload(any(), any())).willAnswer(invocation -> {
            barrier.await();
            return "https://image";
        });
        Callable<BaseCode> request = () -> {
            try {
                receiptService.verify(userId, image);
                return null;
            } catch (CustomException e) {
                return e.getErrorCode();
            }
        };

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<BaseCode>> results = executor.invokeAll(List.of(request, request));
            assertThat(results).extracting(Future::get)
                    .containsExactlyInAnyOrder(null, ReceiptErrorCode.DUPLICATE_RECEIPT);
        } finally {
            executor.shutdownNow();
        }
        assertThat(receiptRepository.count()).isEqualTo(1);
        assertThat(storeRepository.count()).isEqualTo(1);
        verify(s3Uploader).delete("https://image");
    }

    private void givenReceipt(LocalDateTime purchasedAt, int amount, String approvalNumber) {
        given(ocrClient.extract(any(), any())).willReturn(new ReceiptInfo(
                "1018126409", "동네카페", "서울 종로구 대학로 130", purchasedAt, amount, approvalNumber, null));
    }

    private void givenPlace(StoreCategory category) {
        given(kakaoPlaceClient.findStore(any(), any())).willReturn(Optional.of(new KakaoPlace(
                "place-1", "동네카페", category, "서울 종로구 대학로 130",
                new BigDecimal("37.5820000"), new BigDecimal("127.0010000"))));
    }

    private void assertError(BaseCode code) {
        assertThatThrownBy(() -> receiptService.verify(userId, image))
                .isInstanceOfSatisfying(CustomException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }
}

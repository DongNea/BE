package org.example.dongnea.domain.receipt.service;

import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.s3.S3Uploader;
import org.example.dongnea.domain.item.signature.SignatureService;
import org.example.dongnea.domain.receipt.dto.ReceiptInfo;
import org.example.dongnea.domain.receipt.exception.ReceiptErrorCode;
import org.example.dongnea.domain.receipt.util.ReceiptOcrClient;
import org.example.dongnea.domain.store.client.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.time.*;
import java.util.Optional;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReceiptDeadlineTest {
    private final Clock clock = mock(Clock.class);
    private final Instant start = Instant.parse("2026-12-01T01:00:00Z");
    private final SignatureService signatures = mock(SignatureService.class);
    private final ReceiptRegisterService register = mock(ReceiptRegisterService.class);
    private final S3Uploader storage = mock(S3Uploader.class);
    private final KakaoPlaceClient places = mock(KakaoPlaceClient.class);
    private final MockMultipartFile image = new MockMultipartFile("image", "r.jpg", "image/jpeg", new byte[]{1});
    private final ReceiptService service;

    ReceiptDeadlineTest() {
        var ocr = mock(ReceiptOcrClient.class);
        var status = mock(BusinessStatusClient.class);
        when(clock.instant()).thenReturn(start);
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        when(ocr.extract(any(), any())).thenReturn(new ReceiptInfo("1018126409", "가게", "서울",
                LocalDateTime.ofInstant(start, ZoneOffset.UTC), 5000, null, null));
        when(status.getStatus(any())).thenReturn(BusinessStatus.ACTIVE);
        when(places.findStore(any(), any())).thenReturn(place("1"));
        when(storage.upload(any(), any())).thenReturn("first", "second");
        service = new ReceiptService(ocr, places, status, register, storage, clock, signatures);
    }

    private Optional<KakaoPlace> place(String id) {
        return Optional.of(new KakaoPlace(id, id, null, "서울", null, null));
    }

    @Test
    void expiredDraftIsDeletedWithoutRegistration() {
        when(signatures.prepare(any(), any(), any(), any())).thenAnswer(invocation -> {
            when(clock.instant()).thenReturn(start.plusSeconds(450));
            return new SignatureService.Draft(1, "draft");
        });
        assertTimeoutError();
        verify(register, never()).register(any(), any(), any(), any(), any(), any());
        verify(storage).delete("draft");
        verify(storage).delete("first");
    }

    @Test
    void formerlyCollidingPlacesGenerateInParallel() throws Exception {
        when(places.findStore(any(), any())).thenReturn(place("1")).thenReturn(place("122"));
        var barrier = new CyclicBarrier(2);
        when(signatures.prepare(any(), any(), any(), any())).thenAnswer(invocation -> {
            barrier.await(5, TimeUnit.SECONDS);
            return null;
        });
        var pool = Executors.newSingleThreadExecutor();
        try {
            var first = pool.submit(() -> service.verify(1L, image));
            service.verify(2L, image);
            first.get(6, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void samePlaceWaitIsLimitedByRemainingBudget() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        when(signatures.prepare(any(), any(), any(), any())).thenAnswer(invocation -> {
            entered.countDown();
            assertTrue(release.await(5, TimeUnit.SECONDS));
            return null;
        });
        when(storage.upload(any(), any())).thenReturn("first").thenAnswer(invocation -> {
            when(clock.instant()).thenReturn(start.plusMillis(449900));
            return "second";
        });
        var pool = Executors.newSingleThreadExecutor();
        try {
            var first = pool.submit(() -> service.verify(1L, image));
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            assertTimeoutError();
            verify(storage).delete("second");
            release.countDown();
            first.get(5, TimeUnit.SECONDS);
            verify(signatures).prepare(any(), any(), any(), any());
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    private void assertTimeoutError() {
        var error = assertThrows(CustomException.class, () -> service.verify(2L, image));
        assertEquals(ReceiptErrorCode.VERIFY_TIMEOUT, error.getErrorCode());
    }
}

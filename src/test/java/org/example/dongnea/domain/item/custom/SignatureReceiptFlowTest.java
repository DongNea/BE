package org.example.dongnea.domain.item.custom;

import org.example.dongnea.common.s3.S3Uploader;
import org.example.dongnea.domain.receipt.service.ReceiptService;
import org.example.dongnea.domain.receipt.util.ReceiptOcrClient;
import org.example.dongnea.domain.store.client.*;
import org.example.dongnea.domain.store.enums.StoreCategory;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest
class SignatureReceiptFlowTest {
    @MockitoBean ReceiptOcrClient ocrClient;
    @MockitoBean KakaoPlaceClient kakaoPlaceClient;
    @MockitoBean BusinessStatusClient businessStatusClient;
    @MockitoBean S3Uploader s3Uploader;
    @MockitoBean CustomImageClient images;
    @Autowired ReceiptService receipts;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate db;
    @Autowired Clock clock;
    @Autowired ObjectMapper json;

    @Test
    void differentReceiptsShareOneStoreAsset() throws Exception {
        var ocrBuilder = RestClient.builder();
        var ocrServer = MockRestServiceServer.bindTo(ocrBuilder).build();
        var ocr = new ReceiptOcrClient(ocrBuilder, "test");
        String store = "프린 샌드위치";
        for (int i = 1; i <= 2; i++) {
            String fields = json.writeValueAsString(Map.of("businessNumber", "1018126409",
                    "storeName", store, "storeAddress", "경기 화성시", "totalAmount", 5000 * i,
                    "purchasedAt", LocalDate.now(clock) + " 12:00:0" + i, "approvalNumber", "1234567" + i));
            String body = json.writeValueAsString(Map.of("choices", List.of(Map.of("message", Map.of("content", fields)))));
            ocrServer.expect(requestTo("https://api.upstage.ai/v1/information-extraction/chat/completions"))
                    .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
        }
        when(ocrClient.extract(any(), any())).thenAnswer(c -> ocr.extract(c.getArgument(0), c.getArgument(1)));
        when(kakaoPlaceClient.findStore("경기 화성시", store)).thenReturn(Optional.of(new KakaoPlace(
                "prin-test", store, StoreCategory.RESTAURANT, "경기 화성시", BigDecimal.ONE, BigDecimal.ONE)));
        when(businessStatusClient.getStatus("1018126409")).thenReturn(BusinessStatus.ACTIVE);
        when(s3Uploader.upload(any(), any())).thenReturn("receipt-a", "receipt-b");

        var builder = RestClient.builder();
        var gemini = MockRestServiceServer.bindTo(builder).build();
        var client = new CustomImageClient(builder, "test");
        String png = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8DwHwAFgAI/ScLttAAAAABJRU5ErkJggg==";
        gemini.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/interactions"))
                .andExpect(req -> {
                    var body = json.readTree(((MockClientHttpRequest) req).getBodyAsBytes());
                    var text = body.at("/input/0/text").asString();
                    assertThat(text).contains(store + " / RESTAURANT", "a signature low coffee table")
                            .doesNotContain("1018126409", "12345671", "경기 화성시");
                    var dir = Files.createDirectories(Path.of("build", "reports", "signature"));
                    Files.writeString(dir.resolve("prin-prompt.txt"), text);
                    Files.writeString(dir.resolve("prin-request.json"), body.toPrettyString());
                })
                .andRespond(withSuccess("""
                        {"steps":[{"type":"model_output","content":[{"type":"image","data":"%s"}]}]}
                        """.formatted(png), MediaType.APPLICATION_JSON));
        when(images.generateSignature(any(), any(), any())).thenAnswer(c ->
                client.generateSignature(c.getArgument(0), c.getArgument(1), c.getArgument(2)));
        when(s3Uploader.uploadSignatureImage(Base64.getDecoder().decode(png))).thenReturn("https://example.com/prin.png");
        Long a = users.save(User.create("prin-a", "a@prin.test", "A")).getId();
        Long b = users.save(User.create("prin-b", "b@prin.test", "B")).getId();
        try {
            var first = receipts.verify(a, new MockMultipartFile("image", "a.jpg", "image/jpeg", new byte[]{1}));
            var second = receipts.verify(b, new MockMultipartFile("image", "b.jpg", "image/jpeg", new byte[]{2}));
            var x = first.signatureReward();
            var y = second.signatureReward();
            assertThat(first.receiptId()).isNotEqualTo(second.receiptId());
            assertThat(first.store().storeId()).isEqualTo(second.store().storeId());
            assertThat(x.itemId()).isNotNull().isEqualTo(y.itemId());
            assertThat(x.imageUrl()).isEqualTo("https://example.com/prin.png").isEqualTo(y.imageUrl());
            assertThat(x.userItemId()).isNotNull().isNotEqualTo(y.userItemId());
            assertThat(x.isNew() && y.isNew()).isTrue();
            assertThat(db.queryForList("select user_id from user_items where item_id=?", Long.class, x.itemId()))
                    .containsExactlyInAnyOrder(a, b);
            verify(images).generateSignature(store, "RESTAURANT", "a signature low coffee table");
            verify(s3Uploader).uploadSignatureImage(any());
            gemini.verify();
            ocrServer.verify();
            Files.writeString(Path.of("build/reports/signature/prin-results.json"),
                    json.writeValueAsString(List.of(first, second)));
        } finally {
            db.update("delete from user_items where user_id in (?,?)", a,b);
            db.update("delete from receipt where user_id in (?,?)", a,b);
            db.update("delete from items where store_id in (select store_id from store where external_place_id='prin-test')");
            db.update("delete from store where external_place_id='prin-test'");
            db.update("delete from user where user_id in (?,?)", a,b);
        }
    }
}

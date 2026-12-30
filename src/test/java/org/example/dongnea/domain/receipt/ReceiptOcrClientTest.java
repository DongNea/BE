package org.example.dongnea.domain.receipt;

import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.receipt.dto.ReceiptInfo;
import org.example.dongnea.domain.receipt.util.ReceiptOcrClient;
import org.example.dongnea.domain.receipt.exception.ReceiptErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ReceiptOcrClientTest {

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final ReceiptOcrClient client = new ReceiptOcrClient(builder, "key");

    @Test
    void 추출한_값을_정리해서_반환한다() {
        respond("""
                {"businessNumber":"101-81-26409","storeName":"동네카페","storeAddress":"서울 종로구 대학로 130",
                 "purchasedAt":"2026-04-19 16:35:38","totalAmount":"6,200","approvalNumber":"1234-5678","transactionNumber":""}
                """);

        ReceiptInfo info = client.extract(new byte[]{1}, "image/png");

        assertThat(info).isEqualTo(new ReceiptInfo("1018126409", "동네카페", "서울 종로구 대학로 130",
                LocalDateTime.of(2026, 4, 19, 16, 35, 38), 6200, "12345678", null));
        server.verify();
    }

    @Test
    void 결제_시각이_없으면_다시_촬영하도록_한다() {
        respond("""
                {"businessNumber":"1018126409","storeName":"동네카페","storeAddress":"서울 종로구 대학로 130",
                 "purchasedAt":"2026-04-19","totalAmount":"6200"}
                """);
        assertError(ReceiptErrorCode.REQUIRED_FIELD_MISSING);
    }

    @Test
    void 영원_영수증도_허용한다() {
        respond("""
                {"businessNumber":"201-81-21515","storeName":"스타벅스 성신여대정문점","storeAddress":"서울 성북 보문로34길62",
                 "purchasedAt":"2026-12-30 09:43:08","changeDeadline":"2027-01-13","totalAmount":"0","approvalNumber":""}
                """);

        ReceiptInfo info = client.extract(new byte[]{1}, "image/png");

        assertThat(info.amount()).isZero();
        assertThat(info.purchasedAt()).isEqualTo(LocalDateTime.of(2026, 12, 30, 9, 43, 8));
    }

    @Test
    void 취소_영수증은_거부한다() {
        respond("""
                {"businessNumber":"1018126409","storeName":"동네카페","storeAddress":"서울 종로구 대학로 130",
                 "purchasedAt":"2026-04-19 16:35","totalAmount":"-6200"}
                """);
        assertError(ReceiptErrorCode.REQUIRED_FIELD_MISSING);
    }

    @Test
    void API_오류와_빈_응답은_OCR_실패다() {
        server.expect(requestTo("https://api.upstage.ai/v1/information-extraction/chat/completions"))
                .andRespond(withServerError());
        assertError(ReceiptErrorCode.OCR_FAILED);

        server.reset();
        server.expect(requestTo("https://api.upstage.ai/v1/information-extraction/chat/completions"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertError(ReceiptErrorCode.OCR_FAILED);
    }

    private void respond(String content) {
        String body = JsonMapper.builder().build().writeValueAsString(
                Map.of("choices", List.of(Map.of("message", Map.of("content", content)))));
        server.expect(requestTo("https://api.upstage.ai/v1/information-extraction/chat/completions"))
                .andExpect(header("Authorization", "Bearer key"))
                .andExpect(jsonPath("$.model").value("information-extract"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private void assertError(ReceiptErrorCode code) {
        assertThatThrownBy(() -> client.extract(new byte[]{1}, "image/png"))
                .isInstanceOfSatisfying(CustomException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }
}

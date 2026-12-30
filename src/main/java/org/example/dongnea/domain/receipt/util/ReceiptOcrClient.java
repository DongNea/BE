package org.example.dongnea.domain.receipt.util;

import lombok.extern.slf4j.Slf4j;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.receipt.dto.ReceiptInfo;
import org.example.dongnea.domain.receipt.exception.ReceiptErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Upstage Information Extraction API로 영수증 정보를 추출
@Slf4j
@Component
public class ReceiptOcrClient {

    private static final Pattern DATE_TIME = Pattern.compile(
            "(\\d{4})-(\\d{1,2})-(\\d{1,2})[T ]+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?");

    private static final Map<String, Object> RECEIPT_SCHEMA = Map.of(
            "name", "receipt_schema",
            "schema", Map.of(
                    "type", "object",
                    "properties", Map.of(
                            "businessNumber", field("가맹점의 사업자등록번호 10자리. '/' 뒤에 붙은 다른 번호는 제외. 예) 101-81-26409"),
                            "storeName", field("실제 가게/가맹점 이름. 카드사나 결제대행사(VAN) 이름은 제외."),
                            "storeAddress", field("가맹점 주소. 건물번호까지만 포함하고 괄호 안 동 이름, 층, 호수는 제외. 예) 서울 종로구 대학로 130"),
                            "purchasedAt", field("실제로 결제(승인, 판매, 거래)가 이루어진 일시. 보통 시각까지 함께 인쇄되어 있음. "
                                    + "교환/환불/변경/취소 가능 기간, 유효기간, 쿠폰이나 포인트 만료일은 결제 일시가 아니므로 절대 사용하지 말 것. "
                                    + "YYYY-MM-DD HH:mm:ss 형식의 24시간제. 2자리 연도는 2000년대로 변환. "
                                    + "초가 없으면 YYYY-MM-DD HH:mm. 예) 26/04/19 16:35:38 → 2026-04-19 16:35:38"),
                            // 결제 일시와 섞이지 않도록 따로 추출만 하고 사용하지 않음
                            "changeDeadline", field("교환/환불/변경/취소 가능 기간의 날짜. 영수증에 없으면 빈 문자열."),
                            "totalAmount", field("부가세를 포함한 최종 결제 금액. 숫자만. 예) 6,200원 → 6200"),
                            "approvalNumber", field("카드 또는 현금영수증 승인번호. 영수증에 없으면 빈 문자열."),
                            "transactionNumber", field("영수증번호, 거래번호 또는 전표번호. 영수증에 없으면 빈 문자열.")
                    ),
                    "required", List.of("businessNumber", "storeName", "storeAddress", "purchasedAt",
                            "changeDeadline", "totalAmount", "approvalNumber", "transactionNumber")
            )
    );

    private final RestClient restClient;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public ReceiptOcrClient(RestClient.Builder builder, @Value("${upstage.api-key}") String apiKey) {
        this.restClient = builder
                .baseUrl("https://api.upstage.ai")
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .build();
    }

    public ReceiptInfo extract(byte[] image, String contentType) {
        String dataUrl = "data:" + contentType + ";base64," + Base64.getEncoder().encodeToString(image);

        Map<String, Object> body = Map.of(
                "model", "information-extract",
                "messages", List.of(Map.of(
                        "role", "user",
                        "content", List.of(Map.of(
                                "type", "image_url",
                                "image_url", Map.of("url", dataUrl)))
                )),
                "response_format", Map.of("type", "json_schema", "json_schema", RECEIPT_SCHEMA)
        );

        JsonNode fields;
        try {
            String response = restClient.post()
                    .uri("/v1/information-extraction/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            // 추출 결과는 choices[0].message.content 안에 JSON 문자열로 들어 있음
            String content = jsonMapper.readTree(response == null ? "" : response)
                    .path("choices").path(0).path("message").path("content").asString("");
            // 이후 검증에서 실패해도 확인할 수 있도록 추출 직후에 기록
            log.info("영수증 OCR 추출 결과: {}", content.replaceAll("\\s+", " "));
            fields = jsonMapper.readTree(content);
        } catch (RestClientException | JacksonException e) {
            log.error("Upstage 영수증 인식 실패", e);
            throw new CustomException(ReceiptErrorCode.OCR_FAILED);
        }

        if (!fields.isObject()) {
            log.error("Upstage 응답에 추출 결과가 없음");
            throw new CustomException(ReceiptErrorCode.OCR_FAILED);
        }
        return toReceiptInfo(fields);
    }

    private ReceiptInfo toReceiptInfo(JsonNode fields) {
        String businessNumber = digits(text(fields, "businessNumber"));
        String storeName = text(fields, "storeName");
        String storeAddress = text(fields, "storeAddress");
        LocalDateTime purchasedAt = parseDateTime(text(fields, "purchasedAt"));
        Integer amount = parseAmount(text(fields, "totalAmount"));

        if (businessNumber == null || businessNumber.length() != 10
                || storeName == null || storeAddress == null
                || purchasedAt == null || amount == null) {
            throw new CustomException(ReceiptErrorCode.REQUIRED_FIELD_MISSING);
        }

        return new ReceiptInfo(businessNumber, storeName, storeAddress, purchasedAt, amount,
                limit(digits(text(fields, "approvalNumber")), 50),
                limit(text(fields, "transactionNumber"), 100));
    }

    private static Map<String, Object> field(String description) {
        return Map.of("type", "string", "description", description);
    }

    private static String text(JsonNode fields, String name) {
        String value = fields.path(name).asString("").strip();
        return value.isEmpty() ? null : value;
    }

    private static String digits(String value) {
        if (value == null) {
            return null;
        }
        String digits = value.replaceAll("\\D", "");
        return digits.isEmpty() ? null : digits;
    }

    private static String limit(String value, int maxLength) {
        return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private static Integer parseAmount(String value) {
        // 취소 영수증(음수 금액)은 인증 대상이 아님. 기프티콘이나 쿠폰으로 결제한 0원은 허용
        if (value == null || value.startsWith("-")) {
            return null;
        }
        try {
            int amount = Integer.parseInt(value.replaceAll("[,원\\s]", ""));
            return amount >= 0 ? amount : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDateTime parseDateTime(String value) {
        Matcher m = DATE_TIME.matcher(value == null ? "" : value);
        if (!m.find()) {
            return null;
        }
        try {
            return LocalDateTime.of(
                    Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)),
                    Integer.parseInt(m.group(4)), Integer.parseInt(m.group(5)),
                    m.group(6) == null ? 0 : Integer.parseInt(m.group(6)));
        } catch (DateTimeException e) {
            return null;
        }
    }
}

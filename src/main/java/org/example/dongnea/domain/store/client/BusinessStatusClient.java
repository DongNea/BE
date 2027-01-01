package org.example.dongnea.domain.store.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.store.exception.StoreErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

// 카카오 API는 폐업 여부를 알려주지 않아서 국세청 사업자등록 상태조회 API로 확인
@Slf4j
@Component
public class BusinessStatusClient {

    private final RestClient restClient;
    private final String serviceKey;

    public BusinessStatusClient(RestClient.Builder builder, @Value("${nts.service-key}") String serviceKey) {
        this.restClient = builder.baseUrl("https://api.odcloud.kr").build();
        this.serviceKey = serviceKey;
    }

    public BusinessStatus getStatus(String businessNumber) {
        StatusResponse response;
        try {
            response = restClient.post()
                    .uri("/api/nts-businessman/v1/status?serviceKey={key}", serviceKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("b_no", List.of(businessNumber)))
                    .retrieve()
                    .body(StatusResponse.class);
        } catch (RestClientException e) {
            // 연결 오류 메시지에는 인증키가 든 URL이 포함될 수 있어 예외 종류만 남김
            log.error("국세청 사업자 상태조회 실패: {}", e.getClass().getSimpleName());
            throw new CustomException(StoreErrorCode.STORE_CHECK_FAILED);
        }

        if (response == null || response.data() == null || response.data().isEmpty()) {
            log.error("국세청 사업자 상태조회 응답이 비어 있음");
            throw new CustomException(StoreErrorCode.STORE_CHECK_FAILED);
        }

        String code = response.data().get(0).statusCode();
        return switch (code == null ? "" : code) {
            case "01" -> BusinessStatus.ACTIVE;
            case "02", "03" -> BusinessStatus.CLOSED;
            default -> BusinessStatus.UNREGISTERED;
        };
    }

    private record StatusResponse(List<Item> data) {
    }

    private record Item(@JsonProperty("b_stt_cd") String statusCode) {
    }
}

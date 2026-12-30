package org.example.dongnea.domain.Store.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.example.dongnea.common.response.BaseCode;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum StoreErrorCode implements BaseCode {

    STORE_NOT_FOUND(HttpStatus.NOT_FOUND, "STORE4041", "지도에서 확인되지 않는 매장입니다."),
    STORE_CLOSED(HttpStatus.UNPROCESSABLE_CONTENT, "STORE4221", "휴업 또는 폐업한 매장입니다."),
    UNREGISTERED_BUSINESS(HttpStatus.UNPROCESSABLE_CONTENT, "STORE4222", "등록되지 않은 사업자등록번호입니다. 다시 촬영해주세요."),
    UNSUPPORTED_CATEGORY(HttpStatus.UNPROCESSABLE_CONTENT, "STORE4223", "음식점, 카페, 문화시설, 관광명소 영수증만 인증할 수 있습니다."),
    STORE_CHECK_FAILED(HttpStatus.BAD_GATEWAY, "STORE5021", "매장 확인에 실패했습니다. 잠시 후 다시 시도해주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}

package org.example.dongnea.domain.receipt.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.example.dongnea.common.response.BaseCode;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum ReceiptErrorCode implements BaseCode {

    VERIFY_TIMEOUT(HttpStatus.SERVICE_UNAVAILABLE, "RECEIPT5031", "영수증 처리 대기 시간이 지났습니다. 잠시 후 다시 시도해주세요."),

    SIGNATURE_FAILED(HttpStatus.BAD_GATEWAY, "RECEIPT5022", "시그니처 아이템 생성에 실패했습니다. 같은 영수증으로 다시 시도해주세요."),

    INVALID_IMAGE(HttpStatus.BAD_REQUEST, "RECEIPT4001", "JPG 또는 PNG 형식의 영수증 이미지를 올려주세요."),
    NOT_TODAY_RECEIPT(HttpStatus.BAD_REQUEST, "RECEIPT4002", "오늘 결제한 영수증만 인증할 수 있습니다."),
    DUPLICATE_RECEIPT(HttpStatus.CONFLICT, "RECEIPT4091", "이미 인증에 사용된 영수증입니다."),
    REQUIRED_FIELD_MISSING(HttpStatus.UNPROCESSABLE_CONTENT, "RECEIPT4221", "영수증의 필수 정보를 읽지 못했습니다. 다시 촬영해주세요."),
    OCR_FAILED(HttpStatus.BAD_GATEWAY, "RECEIPT5021", "영수증 인식에 실패했습니다. 잠시 후 다시 시도해주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}

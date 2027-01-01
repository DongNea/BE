package org.example.dongnea.domain.store.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.example.dongnea.common.response.BaseCode;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum ReviewErrorCode implements BaseCode {

    INVALID_KEYWORD(HttpStatus.BAD_REQUEST, "REVIEW4001", "선택할 수 없는 리뷰 키워드입니다."),
    RECEIPT_NOT_FOUND(HttpStatus.NOT_FOUND, "REVIEW4041", "내가 인증한 영수증을 찾을 수 없습니다."),
    ALREADY_REVIEWED(HttpStatus.CONFLICT, "REVIEW4091", "이미 리뷰를 작성한 영수증입니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}

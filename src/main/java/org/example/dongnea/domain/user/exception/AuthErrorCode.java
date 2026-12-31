package org.example.dongnea.domain.user.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.example.dongnea.common.response.BaseCode;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum AuthErrorCode implements BaseCode {

    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH4011", "유효하지 않은 Refresh Token입니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "AUTH4012", "인증이 필요합니다."),
    INVALID_GOOGLE_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH4013", "유효하지 않은 구글 로그인 토큰입니다."),

    FORBIDDEN(HttpStatus.FORBIDDEN, "AUTH4030", "접근 권한이 없습니다."),

    INVALID_NICKNAME(HttpStatus.BAD_REQUEST, "MEMBER4001", "사용할 수 없는 닉네임이에요. 한글, 영문, 숫자 2~10자로 입력해주세요."),
    INVALID_PROFILE_IMAGE(HttpStatus.BAD_REQUEST, "MEMBER4002", "프로필 이미지는 JPG 또는 PNG 형식만 올릴 수 있습니다."),
    ALREADY_ONBOARDED(HttpStatus.CONFLICT, "MEMBER4092", "이미 온보딩을 완료한 사용자입니다."),
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "MEMBER4091", "이미 다른 구글 계정으로 가입된 이메일입니다."),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "MEMBER4041", "존재하지 않는 사용자입니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}

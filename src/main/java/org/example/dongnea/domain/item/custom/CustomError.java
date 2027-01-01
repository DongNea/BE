package org.example.dongnea.domain.item.custom;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.response.BaseCode;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
enum CustomError implements BaseCode {
    BALANCE(HttpStatus.CONFLICT, "CUSTOM409_1", "마이 아이템 제작에는 티켓 20장이 필요합니다."),
    STATE(HttpStatus.CONFLICT, "CUSTOM409_2", "미리보기 상태에서만 처리할 수 있습니다."),
    LIMIT(HttpStatus.CONFLICT, "CUSTOM409_3", "무료 재생성 3회를 모두 사용했습니다."),
    UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "CUSTOM503_1", "이미지 생성 서비스가 설정되지 않았습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}

package org.example.dongnea.domain.gacha;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.response.BaseCode;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
enum GachaError implements BaseCode {
    INSUFFICIENT_TICKETS("GACHA409_1", "티켓이 부족합니다."),
    EMPTY_POOL("GACHA409_2", "현재 뽑을 수 있는 아이템이 없습니다.");

    private final HttpStatus httpStatus = HttpStatus.CONFLICT;
    private final String code;
    private final String message;
}

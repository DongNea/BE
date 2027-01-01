package org.example.dongnea.domain.dailyQuest.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.example.dongnea.common.response.BaseCode;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum DailyQuestErrorCode implements BaseCode {

    QUEST_NOT_FOUND(HttpStatus.NOT_FOUND, "QUEST4042", "현재 배정된 퀘스트를 찾을 수 없습니다."),

    NO_NEARBY_STORE(HttpStatus.NOT_FOUND, "QUEST4041", "검색 범위 안에 퀘스트로 만들 매장이 없습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}

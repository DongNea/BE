package org.example.dongnea.domain.dailyQuest.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

public record QuestTimeUpdateRequest(
        @NotNull(message = "일일 퀘스트 시간은 필수입니다.")
        @JsonFormat(pattern = "HH:mm")
        @Schema(type = "string", example = "09:30")
        LocalTime dailyQuestTime
) {
}

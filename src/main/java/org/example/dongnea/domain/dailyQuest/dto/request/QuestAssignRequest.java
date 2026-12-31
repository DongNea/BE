package org.example.dongnea.domain.dailyQuest.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record QuestAssignRequest(
        @NotNull(message = "위도는 필수입니다.")
        @DecimalMin(value = "-90", message = "위도가 올바르지 않습니다.")
        @DecimalMax(value = "90", message = "위도가 올바르지 않습니다.")
        Double latitude,

        @NotNull(message = "경도는 필수입니다.")
        @DecimalMin(value = "-180", message = "경도가 올바르지 않습니다.")
        @DecimalMax(value = "180", message = "경도가 올바르지 않습니다.")
        Double longitude
) {
}

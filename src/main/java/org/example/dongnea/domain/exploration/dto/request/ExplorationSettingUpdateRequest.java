package org.example.dongnea.domain.exploration.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.example.dongnea.domain.exploration.enums.MarkerShape;

public record ExplorationSettingUpdateRequest(
        @NotNull(message = "모양은 필수입니다.")
        @Schema(description = "CIRCLE 원, SQUARE 사각형, STAR 별")
        MarkerShape markerShape,

        @NotNull(message = "색상은 필수입니다.")
        @Pattern(regexp = "#[0-9A-Fa-f]{6}", message = "색상은 #RRGGBB 형식이어야 합니다.")
        @Schema(example = "#E16F5F")
        String markerColor,

        @NotNull(message = "불투명도는 필수입니다.")
        @Min(value = 0, message = "불투명도는 0~100이어야 합니다.")
        @Max(value = 100, message = "불투명도는 0~100이어야 합니다.")
        @Schema(description = "색상 불투명도(%)", example = "100")
        Integer opacity,

        @NotNull(message = "날짜 표시 여부는 필수입니다.")
        Boolean showDate,

        @NotNull(message = "경로 선 표시 여부는 필수입니다.")
        Boolean showRoute
) {
}

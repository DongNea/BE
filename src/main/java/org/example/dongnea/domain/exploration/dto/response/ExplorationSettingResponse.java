package org.example.dongnea.domain.exploration.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import org.example.dongnea.domain.exploration.entity.ExplorationSetting;
import org.example.dongnea.domain.exploration.enums.MarkerShape;

public record ExplorationSettingResponse(
        @Schema(description = "CIRCLE 원, SQUARE 사각형, STAR 별")
        MarkerShape markerShape,
        @Schema(example = "#5B463D")
        String markerColor,
        @Schema(description = "색상 불투명도(%)", example = "100")
        int opacity,
        boolean showDate,
        boolean showRoute
) {
    public static ExplorationSettingResponse from(ExplorationSetting setting) {
        return new ExplorationSettingResponse(setting.getMarkerShape(), setting.getMarkerColor(),
                setting.getOpacity(), setting.isShowDate(), setting.isShowRoute());
    }
}

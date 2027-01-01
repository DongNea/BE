package org.example.dongnea.domain.exploration.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record VisitedCityResponse(
        @Schema(description = "지도와 경로 조회의 cities에 보낼 값", example = "경기 수원시")
        String city,
        @Schema(description = "화면에 표시할 이름", example = "수원시")
        String name,
        @Schema(description = "지금까지 인증한 영수증 수")
        long visitCount
) {
}

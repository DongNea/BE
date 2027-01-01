package org.example.dongnea.domain.exploration.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import org.example.dongnea.domain.exploration.entity.City;

public record CityResponse(
        @Schema(description = "경로 조회의 cityId에 보낼 값")
        Long cityId,
        @Schema(example = "수원시")
        String name
) {
    public static CityResponse from(City city) {
        return new CityResponse(city.getId(), city.getName());
    }
}

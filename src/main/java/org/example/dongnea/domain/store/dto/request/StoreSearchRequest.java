package org.example.dongnea.domain.store.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StoreSearchRequest(
        @NotBlank(message = "검색어를 입력해주세요.")
        @Size(max = 100, message = "검색어는 100자 이하여야 합니다.")
        @Schema(description = "매장 이름", example = "스타벅스")
        String keyword,

        @NotNull(message = "위도는 필수입니다.")
        @DecimalMin(value = "-90", message = "위도가 올바르지 않습니다.")
        @DecimalMax(value = "90", message = "위도가 올바르지 않습니다.")
        @Schema(description = "현재 위치의 위도", example = "37.5926")
        Double latitude,

        @NotNull(message = "경도는 필수입니다.")
        @DecimalMin(value = "-180", message = "경도가 올바르지 않습니다.")
        @DecimalMax(value = "180", message = "경도가 올바르지 않습니다.")
        @Schema(description = "현재 위치의 경도", example = "127.0165")
        Double longitude
) {
}

package org.example.dongnea.domain.user.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import org.example.dongnea.domain.user.enums.Language;

public record LanguageUpdateRequest(
        @NotNull(message = "언어는 필수입니다.")
        @Schema(description = "KO 한국어, EN 영어")
        Language language
) {
}

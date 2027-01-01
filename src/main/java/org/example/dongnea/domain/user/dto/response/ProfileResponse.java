package org.example.dongnea.domain.user.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

public record ProfileResponse(
        String nickname,
        @Schema(description = "기본 프로필이면 null")
        String profileImageUrl
) {
}

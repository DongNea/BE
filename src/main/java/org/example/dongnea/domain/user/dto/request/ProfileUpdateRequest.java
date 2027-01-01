package org.example.dongnea.domain.user.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.web.multipart.MultipartFile;

public record ProfileUpdateRequest(
        @Schema(description = "한글, 영문, 숫자 2~10자. 바꾸지 않아도 현재 닉네임을 전송", example = "감자맛쥐",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String nickname,

        @Schema(description = "JPG 또는 PNG. 생략하면 기존 이미지 유지")
        MultipartFile profileImage
) {
}

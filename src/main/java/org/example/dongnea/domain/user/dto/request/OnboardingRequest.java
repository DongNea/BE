package org.example.dongnea.domain.user.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import org.example.dongnea.domain.user.enums.Language;
import org.springframework.web.multipart.MultipartFile;

public record OnboardingRequest(
        @Schema(description = "한글, 영문, 숫자 2~10자", example = "감자맛쥐", requiredMode = Schema.RequiredMode.REQUIRED)
        String nickname,

        @NotNull(message = "언어는 필수입니다.")
        @Schema(description = "KO 한국어, EN 영어")
        Language language,

        @NotNull(message = "필수 권한 동의가 필요합니다.")
        @AssertTrue(message = "필수 권한 동의가 필요합니다.")
        @Schema(description = "필수 권한(위치정보, 카메라) 동의 여부")
        Boolean agreed,

        @Schema(description = "JPG 또는 PNG. 생략하면 구글 프로필 이미지 유지")
        MultipartFile profileImage
) {
}

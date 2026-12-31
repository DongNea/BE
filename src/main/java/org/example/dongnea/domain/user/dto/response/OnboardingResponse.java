package org.example.dongnea.domain.user.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.enums.Language;

public record OnboardingResponse(
        Long userId,
        String nickname,
        @Schema(description = "기본 프로필이면 null")
        String profileImageUrl,
        Language language,
        boolean onboardingCompleted
) {
    public static OnboardingResponse from(User user) {
        return new OnboardingResponse(user.getId(), user.getName(), user.getProfileImageUrl(),
                user.getLanguage(), user.isOnboardingCompleted());
    }
}

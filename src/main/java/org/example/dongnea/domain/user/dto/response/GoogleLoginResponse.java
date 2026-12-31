package org.example.dongnea.domain.user.dto.response;

import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.enums.Language;

public record GoogleLoginResponse(
        Long userId,
        String name,
        String email,
        String accessToken,
        String refreshToken,
        boolean isNewUser,
        boolean onboardingCompleted,    // false면 온보딩 화면으로 이동. name은 닉네임 placeholder로 사용
        Language language
) {
    public static GoogleLoginResponse of(
            User user,
            TokenRefreshResponse tokenResponse,
            boolean isNewUser
    ) {
        return new GoogleLoginResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                tokenResponse.accessToken(),
                tokenResponse.refreshToken(),
                isNewUser,
                user.isOnboardingCompleted(),
                user.getLanguage()
        );
    }
}

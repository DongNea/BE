package org.example.dongnea.domain.user.dto.response;

import org.example.dongnea.domain.user.entity.User;

public record GoogleLoginResponse(
        Long userId,
        String name,
        String email,
        String accessToken,
        String refreshToken,
        boolean isNewUser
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
                isNewUser
        );
    }
}

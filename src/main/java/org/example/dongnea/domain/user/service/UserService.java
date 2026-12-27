package org.example.dongnea.domain.user.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.config.jwt.JwtTokenProvider;
import org.example.dongnea.domain.user.dto.request.GoogleLoginRequest;
import org.example.dongnea.domain.user.dto.request.TokenRefreshRequest;
import org.example.dongnea.domain.user.dto.response.GoogleLoginResponse;
import org.example.dongnea.domain.user.dto.response.TokenRefreshResponse;
import org.example.dongnea.domain.user.entity.RefreshToken;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.exception.AuthErrorCode;
import org.example.dongnea.domain.user.repository.RefreshTokenRepository;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final GoogleIdTokenVerifier googleIdTokenVerifier;

    @Lazy
    @Autowired
    private UserService self;

    @Transactional
    public TokenRefreshResponse reissue(TokenRefreshRequest request) {
        String refreshTokenValue = request.refreshToken();

        if (!jwtTokenProvider.validateToken(refreshTokenValue)
                || !jwtTokenProvider.isRefreshToken(refreshTokenValue)) {
            throw new CustomException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        User user = userRepository.findById(jwtTokenProvider.getUserId(refreshTokenValue))
                .orElseThrow(() -> new CustomException(AuthErrorCode.INVALID_REFRESH_TOKEN));

        RefreshToken savedRefreshToken = refreshTokenRepository.findByUser(user)
                .orElseThrow(() -> new CustomException(AuthErrorCode.INVALID_REFRESH_TOKEN));

        if (savedRefreshToken.isExpired()
                || !savedRefreshToken.getToken().equals(hashToken(refreshTokenValue))) {
            refreshTokenRepository.delete(savedRefreshToken);
            throw new CustomException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        return issueTokens(user);
    }

    @Transactional
    public void logout(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(AuthErrorCode.UNAUTHORIZED));

        refreshTokenRepository.deleteByUser(user);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public GoogleLoginResponse googleLogin(GoogleLoginRequest request) {
        GoogleIdToken googleIdToken;

        try {
            googleIdToken = googleIdTokenVerifier.verify(request.idToken());
        } catch (Exception e) {
            throw new CustomException(AuthErrorCode.INVALID_GOOGLE_TOKEN);
        }

        if (googleIdToken == null) {
            throw new CustomException(AuthErrorCode.INVALID_GOOGLE_TOKEN);
        }

        GoogleIdToken.Payload payload = googleIdToken.getPayload();

        String googleId = payload.getSubject(); // Google sub: 고유 식별자
        String email = payload.getEmail();
        String name = (String) payload.get("name");

        if (googleId == null
                || email == null
                || !Boolean.TRUE.equals(payload.getEmailVerified())) {
            throw new CustomException(AuthErrorCode.INVALID_GOOGLE_TOKEN);
        }

        email = email.trim().toLowerCase();

        return self.processGoogleLogin(googleId, email, name);
    }

    @Transactional
    protected GoogleLoginResponse processGoogleLogin(
            String googleId,
            String email,
            String name
    ) {
        User user = userRepository.findByGoogleId(googleId).orElse(null);
        boolean isNewUser = false;

        if (user == null) {
            if (userRepository.findByEmail(email).isPresent()) {
                throw new CustomException(AuthErrorCode.DUPLICATE_EMAIL);
            }

            try {
                user = userRepository.save(
                        User.create(googleId, email, name == null || name.isBlank() ? "사용자" : name.strip())
                );
            } catch (DataIntegrityViolationException e) {
                // 동시 요청으로 그 사이에 동일 이메일 계정이 생성된 경우
                throw new CustomException(AuthErrorCode.DUPLICATE_EMAIL);
            }
            isNewUser = true;
        }

        TokenRefreshResponse tokenResponse = issueTokens(user);

        return GoogleLoginResponse.of(user, tokenResponse, isNewUser);
    }

    private TokenRefreshResponse issueTokens(User user) {
        String accessToken = jwtTokenProvider.createAccessToken(user.getId());
        String refreshTokenValue = jwtTokenProvider.createRefreshToken(user.getId());

        /*
         * 한 사용자당 하나의 로그인 세션만 유지한다.
         * 새 로그인 또는 재발급 시 기존 Refresh Token은 폐기된다.
         */
        refreshTokenRepository.deleteByUser(user);

        refreshTokenRepository.save(
                RefreshToken.createRefreshToken(
                        hashToken(refreshTokenValue),
                        user,
                        LocalDateTime.now()
                                .plusSeconds(jwtTokenProvider.getRefreshTokenExpiration() / 1000)
                )
        );

        return TokenRefreshResponse.of(
                accessToken,
                refreshTokenValue,
                jwtTokenProvider.getAccessTokenExpiration()
        );
    }

    private String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 알고리즘을 찾을 수 없습니다.", e);
        }
    }
}


package org.example.dongnea.domain.user.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.example.dongnea.domain.user.dto.request.GoogleLoginRequest;
import org.example.dongnea.domain.user.dto.request.TokenRefreshRequest;
import org.example.dongnea.domain.user.dto.response.GoogleLoginResponse;
import org.example.dongnea.domain.user.dto.response.TokenRefreshResponse;
import org.example.dongnea.domain.user.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "User API", description = "유저 - 구글 로그인/토큰")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class UserController {

    private final UserService userService;

    @Operation(
            summary = "구글 로그인",
            description = "앱에서 받은 구글 ID Token으로 로그인합니다. 처음 가입이면 계정을 만들고 isNewUser=true를 반환합니다.")
    @PostMapping("/login/google")
    public ResponseEntity<ApiResponse<GoogleLoginResponse>> googleLogin(@Valid @RequestBody GoogleLoginRequest request) {
        return ResponseEntity.ok(ApiResponse.onSuccess(userService.googleLogin(request)));
    }

    @Operation(summary = "accessToken 재발급")
    @PostMapping("/reissue")
    public ResponseEntity<ApiResponse<TokenRefreshResponse>> reissue(@Valid @RequestBody TokenRefreshRequest request) {
        return ResponseEntity.ok(ApiResponse.onSuccess(userService.reissue(request)));
    }

    @Operation(summary = "로그아웃")
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@LoginUser Long userId) {
        userService.logout(userId);
        return ResponseEntity.ok(ApiResponse.onSuccess(null));
    }
}

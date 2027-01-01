package org.example.dongnea.domain.user.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.example.dongnea.domain.user.dto.request.LanguageUpdateRequest;
import org.example.dongnea.domain.user.dto.request.ProfileUpdateRequest;
import org.example.dongnea.domain.user.dto.response.ProfileResponse;
import org.example.dongnea.domain.user.service.UserService;
import org.example.dongnea.domain.user.service.UserSettingService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "User Setting API", description = "설정 - 프로필 조회/수정, 언어 수정, 회원 탈퇴")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users/me")
public class UserSettingController {

    private final UserSettingService userSettingService;
    private final UserService userService;

    @Operation(summary = "프로필 조회")
    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<ProfileResponse>> getProfile(@LoginUser Long userId) {
        return ResponseEntity.ok(ApiResponse.onSuccess(userService.getProfile(userId)));
    }

    @Operation(summary = "프로필 수정", description = "닉네임과 프로필 이미지를 수정합니다. 이미지를 바꾸면 기존 이미지는 S3에서 삭제됩니다.")
    @PatchMapping(value = "/profile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ProfileResponse>> updateProfile(
            @LoginUser Long userId, @ModelAttribute ProfileUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.onSuccess(userSettingService.updateProfile(userId, request)));
    }

    @Operation(summary = "언어 수정")
    @PatchMapping("/language")
    public ResponseEntity<ApiResponse<Void>> updateLanguage(
            @LoginUser Long userId, @Valid @RequestBody LanguageUpdateRequest request) {
        userService.updateLanguage(userId, request.language());
        return ResponseEntity.ok(ApiResponse.onSuccess(null));
    }

    @Operation(summary = "회원 탈퇴", description = "회원의 모든 데이터와 S3 이미지를 삭제합니다. 되돌릴 수 없습니다.")
    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> withdraw(@LoginUser Long userId) {
        userSettingService.withdraw(userId);
        return ResponseEntity.ok(ApiResponse.onSuccess(null));
    }
}

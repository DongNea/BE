package org.example.dongnea.domain.user.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.example.dongnea.domain.user.dto.request.OnboardingRequest;
import org.example.dongnea.domain.user.dto.response.OnboardingResponse;
import org.example.dongnea.domain.user.service.OnboardingService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Onboarding API", description = "가입 후 프로필 생성")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/onboarding")
public class OnboardingController {

    private final OnboardingService onboardingService;

    @Operation(
            summary = "온보딩 완료",
            description = "권한 동의, 언어, 닉네임, 프로필 이미지를 한 번에 저장합니다. "
                    + "로그인 응답의 onboardingCompleted가 false인 사용자만 호출할 수 있습니다.")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<OnboardingResponse>> complete(
            @LoginUser Long userId, @Valid @ModelAttribute OnboardingRequest request) {
        return ResponseEntity.ok(ApiResponse.onSuccess(onboardingService.complete(userId, request)));
    }
}

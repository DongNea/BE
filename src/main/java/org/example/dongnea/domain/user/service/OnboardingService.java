package org.example.dongnea.domain.user.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.s3.S3Uploader;
import org.example.dongnea.domain.user.dto.request.OnboardingRequest;
import org.example.dongnea.domain.user.dto.response.OnboardingResponse;
import org.springframework.stereotype.Service;

// S3 업로드가 트랜잭션에 묶이지 않도록 저장은 UserService에서 처리
@Service
@RequiredArgsConstructor
public class OnboardingService {

    private final UserService userService;
    private final ProfileInputHandler profileInputHandler;
    private final S3Uploader s3Uploader;

    public OnboardingResponse complete(Long userId, OnboardingRequest request) {
        String nickname = profileInputHandler.validateNickname(request.nickname());
        String imageUrl = profileInputHandler.uploadImage(request.profileImage());

        try {
            return userService.completeOnboarding(userId, nickname, request.language(), imageUrl);
        } catch (RuntimeException e) {
            s3Uploader.delete(imageUrl);
            throw e;
        }
    }
}

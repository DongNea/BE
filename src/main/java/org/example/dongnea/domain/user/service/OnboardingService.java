package org.example.dongnea.domain.user.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.s3.S3Uploader;
import org.example.dongnea.domain.user.dto.request.OnboardingRequest;
import org.example.dongnea.domain.user.dto.response.OnboardingResponse;
import org.example.dongnea.domain.user.exception.AuthErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.text.Normalizer;
import java.util.Set;
import java.util.regex.Pattern;

// 온보딩 입력 검증과 이미지 업로드. S3 업로드가 트랜잭션에 묶이지 않도록 저장은 UserService에서 처리
@Service
@RequiredArgsConstructor
public class OnboardingService {

    private static final Pattern NICKNAME = Pattern.compile("[가-힣a-zA-Z0-9]{2,10}");
    private static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png");
    private static final String IMAGE_DIR = "profile-images";

    private final UserService userService;
    private final S3Uploader s3Uploader;

    public OnboardingResponse complete(Long userId, OnboardingRequest request) {
        String nickname = validateNickname(request.nickname());
        String imageUrl = uploadImage(request.profileImage());

        try {
            return userService.completeOnboarding(userId, nickname, request.language(), imageUrl);
        } catch (RuntimeException e) {
            s3Uploader.delete(imageUrl);
            throw e;
        }
    }

    private String validateNickname(String nickname) {
        // 기기에 따라 한글 자모가 분리되어 올 수 있어 합친 뒤 검사
        String normalized = nickname == null ? "" : Normalizer.normalize(nickname.strip(), Normalizer.Form.NFC);
        if (!NICKNAME.matcher(normalized).matches()) {
            throw new CustomException(AuthErrorCode.INVALID_NICKNAME);
        }
        return normalized;
    }

    // 이미지를 선택하지 않았으면 null
    private String uploadImage(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            return null;
        }
        if (image.getContentType() == null || !IMAGE_TYPES.contains(image.getContentType())) {
            throw new CustomException(AuthErrorCode.INVALID_PROFILE_IMAGE);
        }
        return s3Uploader.upload(image, IMAGE_DIR);
    }
}

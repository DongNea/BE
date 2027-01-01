package org.example.dongnea.domain.user.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.s3.S3Uploader;
import org.example.dongnea.domain.user.exception.AuthErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.text.Normalizer;
import java.util.Set;
import java.util.regex.Pattern;

// 온보딩과 프로필 수정에서 함께 쓰는 닉네임 검증, 프로필 이미지 업로드
@Component
@RequiredArgsConstructor
public class ProfileInputHandler {

    private static final Pattern NICKNAME = Pattern.compile("[가-힣a-zA-Z0-9]{2,10}");
    private static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png");
    private static final String IMAGE_DIR = "profile-images";

    private final S3Uploader s3Uploader;

    String validateNickname(String nickname) {
        // 기기에 따라 한글 자모가 분리되어 올 수 있어 합친 뒤 검사
        String normalized = nickname == null ? "" : Normalizer.normalize(nickname.strip(), Normalizer.Form.NFC);
        if (!NICKNAME.matcher(normalized).matches()) {
            throw new CustomException(AuthErrorCode.INVALID_NICKNAME);
        }
        return normalized;
    }

    // 이미지를 선택하지 않았으면 null
    String uploadImage(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            return null;
        }
        if (image.getContentType() == null || !IMAGE_TYPES.contains(image.getContentType())) {
            throw new CustomException(AuthErrorCode.INVALID_PROFILE_IMAGE);
        }
        return s3Uploader.upload(image, IMAGE_DIR);
    }
}

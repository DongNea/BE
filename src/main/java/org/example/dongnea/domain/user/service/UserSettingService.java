package org.example.dongnea.domain.user.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.s3.S3Uploader;
import org.example.dongnea.domain.user.dto.request.ProfileUpdateRequest;
import org.example.dongnea.domain.user.dto.response.ProfileResponse;
import org.springframework.stereotype.Service;

// S3 파일은 DB 저장이 끝난 뒤에 지움. 저장에 실패했을 때 사용 중인 파일이 사라지지 않게 하기 위함
@Service
@RequiredArgsConstructor
public class UserSettingService {

    private final UserService userService;
    private final UserWithdrawService userWithdrawService;
    private final ProfileInputHandler profileInputHandler;
    private final S3Uploader s3Uploader;

    public ProfileResponse updateProfile(Long userId, ProfileUpdateRequest request) {
        String nickname = profileInputHandler.validateNickname(request.nickname());
        String newImageUrl = profileInputHandler.uploadImage(request.profileImage());

        String oldImageUrl;
        try {
            oldImageUrl = userService.updateProfile(userId, nickname, newImageUrl);
        } catch (RuntimeException e) {
            s3Uploader.delete(newImageUrl);
            throw e;
        }

        if (newImageUrl == null) {
            return new ProfileResponse(nickname, oldImageUrl);
        }
        s3Uploader.delete(oldImageUrl);
        return new ProfileResponse(nickname, newImageUrl);
    }

    public void withdraw(Long userId) {
        userWithdrawService.withdraw(userId).forEach(s3Uploader::delete);
    }
}

package org.example.dongnea.domain.exploration.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.exploration.dto.request.ExplorationSettingUpdateRequest;
import org.example.dongnea.domain.exploration.dto.response.ExplorationSettingResponse;
import org.example.dongnea.domain.exploration.entity.ExplorationSetting;
import org.example.dongnea.domain.exploration.repository.ExplorationSettingRepository;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.exception.AuthErrorCode;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExplorationSettingService {

    private final ExplorationSettingRepository settingRepository;
    private final UserRepository userRepository;

    // 이 기능이 생기기 전에 가입한 사용자는 행이 없을 수 있어 기본값을 반환
    public ExplorationSettingResponse get(Long userId) {
        return ExplorationSettingResponse.from(settingRepository.findByUserId(userId)
                .orElseGet(() -> ExplorationSetting.createDefault(null)));
    }

    @Transactional
    public ExplorationSettingResponse update(Long userId, ExplorationSettingUpdateRequest request) {
        // 처음 저장할 때 동시에 요청해도 행이 두 번 생성되지 않도록 먼저 잠금
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new CustomException(AuthErrorCode.USER_NOT_FOUND));
        ExplorationSetting setting = settingRepository.findByUserId(userId)
                .orElseGet(() -> ExplorationSetting.createDefault(user));

        setting.update(request.markerShape(), request.markerColor().toUpperCase(Locale.ROOT),
                request.opacity(), request.showDate(), request.showRoute());
        return ExplorationSettingResponse.from(settingRepository.save(setting));
    }
}

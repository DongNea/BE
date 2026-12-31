package org.example.dongnea.domain.dailyQuest.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.store.client.KakaoPlace;
import org.example.dongnea.domain.dailyQuest.dto.response.DailyQuestStatusResponse;
import org.example.dongnea.domain.dailyQuest.exception.DailyQuestErrorCode;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;

// 일일 퀘스트 랜덤 배정. 카카오맵 호출이 트랜잭션에 묶이지 않도록 분리
@Service
@RequiredArgsConstructor
public class DailyQuestAssignService {

    private final DailyQuestService dailyQuestService;
    private final NearbyStorePicker nearbyStorePicker;

    public DailyQuestStatusResponse assign(Long userId, double latitude, double longitude) {
        DailyQuestStatusResponse status = dailyQuestService.getStatus(userId);
        if (!status.assignable()) {
            return status;
        }

        List<KakaoPlace> places = nearbyStorePicker.pick(latitude, longitude, DailyQuestService.ASSIGN_COUNT);
        if (places.isEmpty()) {
            throw new CustomException(DailyQuestErrorCode.NO_NEARBY_STORE);
        }

        try {
            return dailyQuestService.create(userId, places);
        } catch (DataIntegrityViolationException e) {
            // 다른 사용자가 같은 매장을 먼저 저장한 경우. 다시 실행하면 저장된 매장을 사용함
            return dailyQuestService.create(userId, places);
        }
    }
}

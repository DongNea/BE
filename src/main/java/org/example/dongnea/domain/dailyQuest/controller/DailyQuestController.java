package org.example.dongnea.domain.dailyQuest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.example.dongnea.domain.dailyQuest.dto.request.QuestAssignRequest;
import org.example.dongnea.domain.dailyQuest.dto.request.QuestTimeUpdateRequest;
import org.example.dongnea.domain.dailyQuest.dto.response.DailyQuestStatusResponse;
import org.example.dongnea.domain.dailyQuest.service.DailyQuestAssignService;
import org.example.dongnea.domain.dailyQuest.service.DailyQuestService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Daily Quest API", description = "일일 퀘스트")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/daily-quests")
public class DailyQuestController {

    private final DailyQuestService dailyQuestService;
    private final DailyQuestAssignService dailyQuestAssignService;

    @Operation(
            summary = "일일 퀘스트 현황 조회",
            description = "진행 중인 퀘스트와 달성 현황을 조회합니다. assignable=true면 새 퀘스트를 받을 수 있으니 배정 API를 호출하세요.")
    @GetMapping
    public ResponseEntity<ApiResponse<DailyQuestStatusResponse>> getStatus(@LoginUser Long userId) {
        return ResponseEntity.ok(ApiResponse.onSuccess(dailyQuestService.getStatus(userId)));
    }

    @Operation(
            summary = "일일 퀘스트 배정",
            description = "현재 위치 반경 1.5km에서 5곳을 선정하고 부족하면 2, 3, 5, 10, 20km 순으로 확대합니다. 가까운 반경의 후보를 우선하며 회차당 최대 3개를 완료할 수 있습니다. "
                    + "아직 받을 시간이 아니면 새로 만들지 않고 현재 상태를 반환합니다. 위치는 저장하지 않습니다.")
    @PostMapping
    public ResponseEntity<ApiResponse<DailyQuestStatusResponse>> assign(
            @LoginUser Long userId, @Valid @RequestBody QuestAssignRequest request) {
        return ResponseEntity.ok(ApiResponse.onSuccess(
                dailyQuestAssignService.assign(userId, request.latitude(), request.longitude())));
    }

    @Operation(
            summary = "일일 퀘스트 받는 시간 변경",
            description = "진행 중인 퀘스트의 만료 시간은 그대로이고, 다음 퀘스트부터 새 시간이 적용됩니다.")
    @PatchMapping("/time")
    public ResponseEntity<ApiResponse<DailyQuestStatusResponse>> updateQuestTime(
            @LoginUser Long userId, @Valid @RequestBody QuestTimeUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.onSuccess(
                dailyQuestService.updateQuestTime(userId, request.dailyQuestTime())));
    }
}

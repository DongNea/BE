package org.example.dongnea.domain.dailyQuest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.example.dongnea.common.response.PageResponse;
import org.example.dongnea.domain.dailyQuest.dto.response.QuestResponses.*;
import org.example.dongnea.domain.dailyQuest.service.DailyQuestService;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Daily Quest API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/quests")
public class QuestQueryController {
    private final DailyQuestService service;

    @Operation(summary = "일일 퀘스트 목록 조회", description = "유효한 배정 최대 5개를 조회합니다. assignable이면 POST /api/daily-quests로 위치를 보내 배정받을 수 있습니다.")
    @GetMapping("/daily")
    public ApiResponse<Daily> daily(@LoginUser Long userId) {
        return ApiResponse.onSuccess(service.daily(userId));
    }

    @Operation(summary = "일일 퀘스트 상세 조회", description = "현재 회차의 매장 정보와 완료 가능 여부를 조회합니다. 타인 또는 만료된 퀘스트는 404입니다.")
    @GetMapping("/daily/{questId}")
    public ApiResponse<QuestDetail> detail(@LoginUser Long userId, @PathVariable long questId) {
        return ApiResponse.onSuccess(service.detail(userId, questId));
    }

    @Operation(summary = "일일 퀘스트 진행 현황 조회", description = "최대 3개 완료 기준 진행률과 획득 티켓, 방문한 퀘스트 매장을 반환합니다.")
    @GetMapping("/daily/progress")
    public ApiResponse<Progress> progress(@LoginUser Long userId) {
        return ApiResponse.onSuccess(service.progress(userId));
    }

    @Operation(summary = "누적 퀘스트 현황 조회", description = "전체 완료 횟수, 현재 보유 티켓과 퀘스트로 받은 누적 티켓을 조회합니다.")
    @GetMapping("/summary")
    public ApiResponse<QuestSummary> summary(@LoginUser Long userId) {
        return ApiResponse.onSuccess(service.summary(userId));
    }

    @Operation(summary = "달성 퀘스트 기록", description = "전체 회차 완료 시각 최신순. page는 0부터, size는 1~100입니다.")
    @GetMapping("/completed")
    public ApiResponse<PageResponse<Completed>> completed(@LoginUser Long userId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.onSuccess(service.completed(userId, page, size));
    }
}

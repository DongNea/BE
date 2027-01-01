package org.example.dongnea.domain.exploration.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.example.dongnea.domain.exploration.dto.request.ExplorationSettingUpdateRequest;
import org.example.dongnea.domain.exploration.dto.response.ExplorationMapResponse;
import org.example.dongnea.domain.exploration.dto.response.ExplorationRouteResponse;
import org.example.dongnea.domain.exploration.dto.response.ExplorationSettingResponse;
import org.example.dongnea.domain.exploration.dto.response.ExplorationStoreResponse;
import org.example.dongnea.domain.exploration.dto.response.VisitedCityResponse;
import org.example.dongnea.domain.exploration.service.CityService;
import org.example.dongnea.domain.exploration.service.ExplorationService;
import org.example.dongnea.domain.exploration.service.ExplorationSettingService;
import org.example.dongnea.domain.exploration.service.ExplorationStoreService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Exploration API", description = "탐험 기록")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/explorations")
public class ExplorationController {

    private final ExplorationService explorationService;
    private final ExplorationSettingService settingService;
    private final CityService cityService;
    private final ExplorationStoreService storeService;

    @Operation(
            summary = "탐험 지도 조회",
            description = "기간 안에 영수증을 인증한 매장과 매장을 잇는 선, 지도 설정을 조회합니다. "
                    + "기본 지도 화면은 파라미터 없이 호출하면 한 달 전부터 오늘까지의 기록을 반환합니다.")
    @GetMapping("/map")
    public ResponseEntity<ApiResponse<ExplorationMapResponse>> getMap(
            @LoginUser Long userId,
            @Parameter(description = "시작일. 생략하면 종료일의 한 달 전", example = "2026-11-23")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "종료일(포함). 생략하면 오늘", example = "2026-12-23")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "방문한 지역 목록의 city. 여러 개 가능하며 생략하면 전체 지역")
            @RequestParam(required = false) List<String> cities) {
        return ResponseEntity.ok(ApiResponse.onSuccess(explorationService.getMap(userId, from, to, cities)));
    }

    @Operation(
            summary = "탐험 지도의 매장 정보 조회",
            description = "지도에서 도형을 눌렀을 때 보여줄 매장 정보와 내 획득 기록을 조회합니다. "
                    + "방문 기록은 지도에 표시한 기간이 아니라 전체 기간 기준입니다.")
    @GetMapping("/stores/{storeId}")
    public ResponseEntity<ApiResponse<ExplorationStoreResponse>> getStore(
            @LoginUser Long userId, @PathVariable Long storeId) {
        return ResponseEntity.ok(ApiResponse.onSuccess(storeService.get(userId, storeId)));
    }

    @Operation(summary = "내가 방문한 지역 조회", description = "영수증을 인증한 적이 있는 시/군을 많이 방문한 순으로 조회합니다.")
    @GetMapping("/cities/visited")
    public ResponseEntity<ApiResponse<List<VisitedCityResponse>>> getVisitedCities(@LoginUser Long userId) {
        return ResponseEntity.ok(ApiResponse.onSuccess(cityService.getVisitedCities(userId)));
    }

    @Operation(summary = "영상 이동 경로 조회", description = "기간 안에 고른 지역들에서 방문한 기록을 모두 합쳐 시간 순으로 조회합니다.")
    @GetMapping("/route")
    public ResponseEntity<ApiResponse<ExplorationRouteResponse>> getRoute(
            @LoginUser Long userId,
            @Parameter(description = "시작일. 생략하면 종료일의 한 달 전", example = "2026-11-23")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "종료일(포함). 생략하면 오늘", example = "2026-12-23")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "방문한 지역 목록의 city. 여러 개 가능하며 생략하면 전체 지역")
            @RequestParam(required = false) List<String> cities) {
        return ResponseEntity.ok(ApiResponse.onSuccess(explorationService.getRoute(userId, from, to, cities)));
    }

    @Operation(summary = "탐험 지도 설정 조회", description = "수정한 적이 없으면 기본값을 반환합니다.")
    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<ExplorationSettingResponse>> getSettings(@LoginUser Long userId) {
        return ResponseEntity.ok(ApiResponse.onSuccess(settingService.get(userId)));
    }

    @Operation(summary = "탐험 지도 설정 수정", description = "적용하기를 누를 때 모양, 색상, 불투명도, 표시 여부를 모두 보냅니다.")
    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<ExplorationSettingResponse>> updateSettings(
            @LoginUser Long userId, @Valid @RequestBody ExplorationSettingUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.onSuccess(settingService.update(userId, request)));
    }
}

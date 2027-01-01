package org.example.dongnea.domain.store.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.example.dongnea.domain.store.dto.request.NearbyStoreRequest;
import org.example.dongnea.domain.store.dto.request.StoreSearchRequest;
import org.example.dongnea.domain.store.dto.response.NearbyStoreResponse;
import org.example.dongnea.domain.store.dto.response.StoreInfoResponse;
import org.example.dongnea.domain.store.service.NearbyStoreService;
import org.example.dongnea.domain.store.service.StoreInfoService;
import org.example.dongnea.domain.store.service.StoreSearchService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Store API", description = "동네지도의 매장")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/stores")
public class StoreController {

    private final NearbyStoreService nearbyStoreService;
    private final StoreSearchService storeSearchService;
    private final StoreInfoService storeInfoService;

    @Operation(
            summary = "매장 검색",
            description = "현재 위치 20km 안에서 카카오맵으로 매장을 검색해 가까운 순으로 최대 15곳을 조회합니다. "
                    + "처음 보는 매장은 저장한 뒤 반환하므로 모든 결과에 storeId가 있습니다.")
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<StoreInfoResponse>>> search(
            @LoginUser Long userId, @ParameterObject @Valid @ModelAttribute StoreSearchRequest request) {
        return ResponseEntity.ok(ApiResponse.onSuccess(storeSearchService.search(
                userId, request.keyword(), request.latitude(), request.longitude())));
    }

    @Operation(summary = "매장 정보 조회", description = "지도에서 아이콘을 눌렀을 때 하단에 보여줄 매장 정보를 조회합니다.")
    @GetMapping("/{storeId}")
    public ResponseEntity<ApiResponse<StoreInfoResponse>> getStore(
            @LoginUser Long userId, @PathVariable Long storeId) {
        return ResponseEntity.ok(ApiResponse.onSuccess(storeInfoService.getStore(userId, storeId)));
    }

    @Operation(
            summary = "주변 매장 아이콘 조회",
            description = "현재 위치 반경 500m 안에서 아이콘이 만들어진 매장을 가까운 순으로 조회합니다. "
                    + "visited=false는 다른 사용자가 방문해 아이콘은 있지만 나는 아직 얻지 못한 매장입니다.")
    @GetMapping("/nearby")
    public ResponseEntity<ApiResponse<List<NearbyStoreResponse>>> getNearbyStores(
            @LoginUser Long userId, @ParameterObject @Valid @ModelAttribute NearbyStoreRequest request) {
        return ResponseEntity.ok(ApiResponse.onSuccess(
                nearbyStoreService.getNearbyStores(userId, request.latitude(), request.longitude())));
    }
}

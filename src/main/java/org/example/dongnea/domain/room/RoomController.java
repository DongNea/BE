package org.example.dongnea.domain.room;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.example.dongnea.domain.item.entity.Item;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;
import static org.example.dongnea.domain.room.RoomDtos.*;

@RestController
@RequiredArgsConstructor
@Tag(name = "Room API", description = "마이룸 배치, 보유 아이템, 공유")
public class RoomController {
    private final RoomService service;
    private final RoomInventory inventory;

    @Value("${room.share-base-url:}")
    private String shareBaseUrl;

    @Operation(summary = "마이룸 조회", description = "처음 조회하면 빈 방을 생성합니다. 아이템은 zIndex 오름차순입니다.")
    @GetMapping("/api/rooms/me")
    public ApiResponse<MyRoom> get(@LoginUser Long uid) {
        return ApiResponse.onSuccess(service.get(uid));
    }

    @Operation(summary = "룸 배치 저장", description = "현재 배치 전체를 교체하고 프리셋 선택을 해제합니다. 미보유, 비활성 또는 중복 개체는 400입니다.")
    @PutMapping("/api/rooms/me/layout")
    public ApiResponse<MyRoom> save(@LoginUser Long uid, @Valid @RequestBody Layout layout) {
        return ApiResponse.onSuccess(service.save(uid, layout));
    }

    @Operation(summary = "보유 아이템 목록 조회", description = "활성 아이템을 종류별로 묶어 배치 수량과 남은 개체 ID를 반환합니다. 필터 생략 시 전체입니다.")
    @GetMapping("/api/items/owned")
    public ApiResponse<List<Owned>> owned(@LoginUser Long uid,
            @Parameter(description = "가구, 소품, 러그, 벽장식") @RequestParam(required = false) Item.Category category,
            @Parameter(description = "시그니처 또는 마이 아이템") @RequestParam(required = false) Item.Type itemType,
            @Parameter(description = "획득 시간 기준 최신순 또는 오래된순") @RequestParam(defaultValue = "LATEST") Sort sort) {
        return ApiResponse.onSuccess(inventory.owned(uid, category, itemType, sort));
    }

    @Operation(summary = "마이룸 공유", description = "현재 방을 공개하는 링크를 발급하거나 재사용합니다. enabled=false로 기존 링크를 폐기합니다.")
    @PostMapping("/api/rooms/me/share")
    public ApiResponse<ShareLink> share(@LoginUser Long uid, @RequestParam(defaultValue = "true") boolean enabled) {
        String token = service.share(uid, enabled);
        String base = shareBaseUrl.isBlank() ? ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/rooms/shared").toUriString() : shareBaseUrl.replaceFirst("/+$", "");
        return ApiResponse.onSuccess(new ShareLink(enabled, enabled ? base + "/" + token : null));
    }

    @Operation(summary = "공유된 방 조회", description = "로그인 없이 링크로 공개 프로필과 배치를 조회합니다. 요청마다 조회 수가 증가합니다.")
    @SecurityRequirements
    @GetMapping("/api/rooms/shared/{token}")
    public ApiResponse<SharedRoom> shared(@PathVariable String token) {
        return ApiResponse.onSuccess(service.shared(token));
    }
}

package org.example.dongnea.domain.room;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import static org.example.dongnea.domain.room.RoomDtos.*;

@RestController
@RequestMapping("/api/rooms/me/presets")
@RequiredArgsConstructor
@Tag(name = "Preset API", description = "본인의 방 배치를 최대 3개까지 저장합니다. 다른 사용자의 프리셋은 404입니다.")
public class PresetController {
    private final RoomService service;

    @Operation(summary = "프리셋 목록 조회", description = "슬롯 순서로 미리보기 배치와 적용 여부를 반환합니다.")
    @GetMapping
    public ApiResponse<Presets> list(@LoginUser Long uid) {
        return ApiResponse.onSuccess(service.list(uid));
    }

    @Operation(summary = "프리셋 생성", description = "현재 저장된 방을 첫 빈 슬롯에 저장하고 적용합니다. 슬롯이 모두 차면 409입니다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PresetView> create(@LoginUser Long uid, @Valid @RequestBody PresetName body) {
        return ApiResponse.created(service.create(uid, body.name()));
    }

    @Operation(summary = "프리셋 덮어쓰기", description = "슬롯과 이름을 유지하고 현재 방의 배치로 교체합니다.")
    @PutMapping("/{presetId}")
    public ApiResponse<PresetView> overwrite(@LoginUser Long uid, @PathVariable long presetId) {
        return ApiResponse.onSuccess(service.overwrite(uid, presetId));
    }

    @Operation(summary = "프리셋 불러오기", description = "모든 아이템을 배치할 수 있을 때만 현재 방의 이름과 배치를 교체합니다.")
    @PostMapping("/{presetId}/apply")
    public ApiResponse<MyRoom> apply(@LoginUser Long uid, @PathVariable long presetId) {
        return ApiResponse.onSuccess(service.apply(uid, presetId));
    }

    @Operation(summary = "프리셋 삭제", description = "현재 방의 배치는 유지됩니다.")
    @DeleteMapping("/{presetId}")
    public ApiResponse<Void> delete(@LoginUser Long uid, @PathVariable long presetId) {
        service.delete(uid, presetId);
        return ApiResponse.onSuccess(null);
    }

    @Operation(summary = "프리셋 이름 수정", description = "적용 중인 프리셋이면 방 이름도 변경합니다.")
    @PatchMapping("/{presetId}")
    public ApiResponse<Void> rename(@LoginUser Long uid, @PathVariable long presetId,
                                    @Valid @RequestBody PresetName body) {
        service.rename(uid, presetId, body.name());
        return ApiResponse.onSuccess(null);
    }
}

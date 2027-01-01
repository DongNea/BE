package org.example.dongnea.domain.item.custom;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
import static org.example.dongnea.domain.item.custom.CustomDtos.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/items/custom")
@Tag(name = "Custom Item API", description = "마이 아이템 제작 · 주문당 20장, 무료 재생성 최대 3회")
public class CustomItemController {
    private final CustomItemService service;

    @GetMapping("/options")
    @Operation(summary = "주문서 선택지, 티켓 잔액 및 제작 비용 조회")
    public ApiResponse<Options> options(@LoginUser Long uid) {
        return ApiResponse.onSuccess(service.options(uid));
    }

    @PostMapping("/generate")
    @Operation(summary = "마이 아이템 생성 요청", description = "20장 차감 후 비동기로 생성합니다. 동일 UUID로 재시도하면 추가 결제 없이 기존 주문을 반환합니다. 최초 생성 실패 시 전액 환불합니다.")
    public ApiResponse<Result> generate(@LoginUser Long uid, @Valid @RequestBody Order order) {
        return ApiResponse.onSuccess(service.generate(uid, order));
    }

    @GetMapping("/{requestId}")
    @Operation(summary = "제작 상태 조회", description = "PENDING 대기, GENERATING 생성 중, PREVIEW 확정 가능, FAILED 환불 완료, CONFIRMED 지급 완료")
    public ApiResponse<Result> get(@LoginUser Long uid, @PathVariable UUID requestId) {
        return ApiResponse.onSuccess(service.get(uid, requestId));
    }

    @PostMapping("/{requestId}/regenerate")
    @Operation(summary = "같은 주문서로 다시 생성", description = "최초 생성 제외 3회 무료. 실패 시 이전 이미지와 남은 횟수가 유지됩니다.")
    public ApiResponse<Result> regenerate(@LoginUser Long uid, @PathVariable UUID requestId,
            @Parameter(description = "현재 미리보기 응답의 regenerationCount. 첫 재생성은 0") @RequestParam int regenerationCount) {
        return ApiResponse.onSuccess(service.regenerate(uid, requestId, regenerationCount));
    }

    @PostMapping("/{requestId}/confirm")
    @Operation(summary = "미리보기 확정 및 아이템 지급", description = "shareInGacha가 true일 때만 타인의 가챠에 포함됩니다. 확정 이후 재호출은 최초 확정 결과를 반환합니다.")
    public ApiResponse<Result> confirm(@LoginUser Long uid, @PathVariable UUID requestId,
                                       @Valid @RequestBody Confirm body) {
        return ApiResponse.onSuccess(service.confirm(uid, requestId, body));
    }
}

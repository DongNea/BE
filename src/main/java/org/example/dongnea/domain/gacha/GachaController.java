package org.example.dongnea.domain.gacha;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.springframework.web.bind.annotation.*;

import static org.example.dongnea.domain.gacha.GachaDtos.*;

@RestController
@RequestMapping("/api/gachas")
@RequiredArgsConstructor
@Tag(name = "Gacha API", description = "마이 아이템 뽑기")
public class GachaController {
    private final GachaService service;

    @GetMapping
    @Operation(summary = "가챠 목록 조회", description = "티켓 잔액, 소모량, 다른 사용자가 가챠 공유를 허용한 활성 마이 아이템과 균등 확률을 반환합니다.")
    public ApiResponse<Catalog> list(@LoginUser Long uid) {
        return ApiResponse.onSuccess(service.list(uid));
    }

    @PostMapping("/draw")
    @Operation(summary = "가챠 실행", description = """
            1회 10장, 중복 획득 가능. 결과는 즉시 지급되고 확성기에 표시됩니다.
            같은 requestId를 다시 보내면 최초 결과를 반환합니다. 새 뽑기마다 새 UUID를 사용하세요.
            409 GACHA409_1 티켓 부족, GACHA409_2 출현 아이템 없음.
            """)
    public ApiResponse<DrawResult> draw(@LoginUser Long uid, @Valid @RequestBody DrawRequest request) {
        return ApiResponse.onSuccess(service.draw(uid, request));
    }

    @GetMapping("/results/{drawId}")
    @Operation(summary = "가챠 결과 조회", description = "뽑기 당시 신규 여부와 전후 잔액을 조회합니다. 타인의 결과는 404입니다.")
    public ApiResponse<DrawResult> result(@LoginUser Long uid, @PathVariable long drawId) {
        return ApiResponse.onSuccess(service.get(uid, drawId));
    }
}

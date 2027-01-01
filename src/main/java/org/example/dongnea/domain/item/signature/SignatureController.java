package org.example.dongnea.domain.item.signature;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@Tag(name = "Signature Item API")
public class SignatureController {
    private final SignatureService service;

    @GetMapping("/api/stores/{storeId}/items")
    @Operation(summary = "매장 시그니처 아이템 조회", description = """
            전 사용자 공통 5개 슬롯을 반환합니다. 1·3·6·9·12일째 첫 인증에서 차례대로 획득합니다.
            UNDISCOVERED는 아직 아무도 발견하지 않은 아이템으로 imageUrl에 선물 상자를 반환합니다.
            UNOWNED 미보유, OWNED 보유 상태는 실제 아이템 이미지를 반환합니다. 조회만으로 이미지를 생성하지 않습니다.
            """)
    public ApiResponse<SignatureService.Collection> list(@LoginUser Long uid, @PathVariable Long storeId) {
        return ApiResponse.onSuccess(service.list(uid, storeId));
    }
}

package org.example.dongnea.domain.broadcast;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.response.ApiResponse;
import org.example.dongnea.common.response.ErrorCode;
import org.example.dongnea.common.response.PageResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/broadcasts")
@RequiredArgsConstructor
@Tag(name = "Broadcast API", description = "로그인 사용자에게 공유된 아이템 획득 및 제작 소식")
public class BroadcastController {
    private final BroadcastService service;

    @GetMapping
    @Operation(summary = "확성기 조회", description = "지도 배너에 표시할 최신 소식 한 건을 조회합니다. 소식이 없으면 latest는 null입니다.")
    public ApiResponse<BroadcastService.Latest> latest() {
        return ApiResponse.onSuccess(service.latest());
    }

    @GetMapping("/list")
    @Operation(summary = "확성기 목록 조회", description = "최신순으로 조회합니다. page는 0부터, size는 1~100입니다.")
    public ApiResponse<PageResponse<BroadcastService.News>> list(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new CustomException(ErrorCode.BAD_REQUEST);
        }
        return ApiResponse.onSuccess(service.list(page, size));
    }
}

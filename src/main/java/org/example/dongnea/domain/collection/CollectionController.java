package org.example.dongnea.domain.collection;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.response.ApiResponse;
import org.example.dongnea.common.response.ErrorCode;
import org.example.dongnea.common.response.PageResponse;
import org.example.dongnea.domain.item.entity.Item.Category;
import org.springframework.web.bind.annotation.*;

import static org.example.dongnea.domain.collection.CollectionResponse.*;

@Tag(name = "Collection API", description = "내 컬렉션 · 로그인한 사용자의 보유 아이템과 수집 현황")
@RestController
@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200",
        description = "조회 성공", useReturnTypeSchema = true)
@RequestMapping("/api/collections")
@RequiredArgsConstructor
public class CollectionController {
    private final CollectionService service;

    @Operation(summary = "전체 컬렉션 조회", description = """
            보유 중인 활성 아이템을 종류별로 한 번씩 반환합니다. 미보유 아이템은 표시하지 않습니다.
            같은 아이템을 일반 획득과 가챠로 모두 얻었다면 두 필터에서 각각 조회할 수 있습니다.
            필터를 적용해도 정렬과 신규 표시의 기준은 해당 아이템의 최초 획득 시각입니다.
            """)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
            description = "필터 또는 정렬 값이 잘못되었거나 페이지 범위를 벗어났습니다.", content = @Content)
    @GetMapping
    public ApiResponse<PageResponse<Card>> list(
            @LoginUser Long userId,
            @Parameter(description = "분류 생략 시 전체. FURNITURE 가구, PROP 소품, RUG 러그, WALL_DECOR 벽장식")
            @RequestParam(required = false) Category category,
            @Parameter(description = "ALL 전체, SIGNATURE 가챠 외 경로로 얻은 시그니처, CUSTOM 마이 아이템, GACHA 가챠 획득")
            @RequestParam(defaultValue = "ALL") Source source,
            @Parameter(description = "최초 획득일 기준 LATEST 최신순, OLDEST 오래된순")
            @RequestParam(defaultValue = "LATEST") Order sort,
            @Parameter(description = "0부터 시작하는 페이지 번호", schema = @Schema(minimum = "0"))
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지당 아이템 수", schema = @Schema(minimum = "1", maximum = "100"))
            @RequestParam(defaultValue = "30") int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new CustomException(ErrorCode.BAD_REQUEST);
        }
        return ApiResponse.onSuccess(service.list(userId, category, source, sort, page, size));
    }

    @Operation(summary = "컬렉션 상세 조회", description = """
            보유 아이템의 매장 정보, 최초 획득일, 보유 수량과 본인의 방문 기록을 조회합니다.
            연결된 매장이 없으면 store는 null, 방문 횟수는 0, 리뷰 키워드는 빈 배열입니다.
            """)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404",
            description = "존재하지 않거나 보유하지 않은 아이템 또는 비활성 아이템입니다.", content = @Content)
    @GetMapping("/{itemId}")
    public ApiResponse<Detail> detail(@LoginUser Long userId,
            @Parameter(description = "컬렉션 목록에서 받은 아이템 ID", example = "12") @PathVariable long itemId) {
        return ApiResponse.onSuccess(service.detail(userId, itemId));
    }

    @Operation(summary = "컬렉션 수집 현황 조회", description = """
            전체 활성 시그니처 아이템과 본인이 생성하거나 보유한 활성 아이템을 대상으로 계산합니다.
            중복 획득은 한 종류로 집계하며 목록 필터는 적용하지 않습니다. 수집 대상이 없으면 수집률은 0입니다.
            """)
    @GetMapping("/summary")
    public ApiResponse<Summary> summary(@LoginUser Long userId) {
        return ApiResponse.onSuccess(service.summary(userId));
    }
}

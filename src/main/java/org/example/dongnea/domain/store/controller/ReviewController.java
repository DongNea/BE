package org.example.dongnea.domain.store.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.example.dongnea.domain.store.dto.request.ReviewCreateRequest;
import org.example.dongnea.domain.store.dto.response.ReviewCreateResponse;
import org.example.dongnea.domain.store.dto.response.StoreReviewResponse;
import org.example.dongnea.domain.store.service.ReviewService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Review API", description = "매장 키워드 리뷰")
@RestController
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @Operation(summary = "매장 리뷰 조회", description = "방문자 리뷰 수와 키워드별 선택 수를 많은 순으로 조회합니다.")
    @GetMapping("/api/stores/{storeId}/reviews")
    public ResponseEntity<ApiResponse<StoreReviewResponse>> getStoreReviews(@PathVariable Long storeId) {
        return ResponseEntity.ok(ApiResponse.onSuccess(reviewService.getStoreReviews(storeId)));
    }

    @Operation(
            summary = "리뷰 작성(확성기로 자랑하기)",
            description = "인증한 영수증의 매장에 키워드 리뷰를 남기고, 그 영수증으로 얻은 아이템을 확성기에 공유합니다. "
                    + "영수증 하나에 한 번만 작성할 수 있습니다.")
    @PostMapping("/api/reviews")
    public ResponseEntity<ApiResponse<ReviewCreateResponse>> create(
            @LoginUser Long userId, @Valid @RequestBody ReviewCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(reviewService.create(userId, request)));
    }
}

package org.example.dongnea.domain.store.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record ReviewCreateResponse(
        Long reviewId,
        Long storeId,
        List<String> keywords,
        @Schema(description = "확성기에 올린 소식 ID. 이 영수증으로 얻은 아이템이 없으면 null")
        Long broadcastId
) {
}

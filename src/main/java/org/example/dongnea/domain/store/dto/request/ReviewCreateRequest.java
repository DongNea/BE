package org.example.dongnea.domain.store.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record ReviewCreateRequest(
        @NotNull(message = "영수증 ID는 필수입니다.")
        @Schema(description = "영수증 인증 응답의 receiptId")
        Long receiptId,

        @NotEmpty(message = "키워드를 1개 이상 선택해주세요.")
        @Schema(example = "[\"메뉴가 다양해요\", \"재료가 신선해요\"]")
        List<String> keywords
) {
}

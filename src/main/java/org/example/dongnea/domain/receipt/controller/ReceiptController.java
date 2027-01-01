package org.example.dongnea.domain.receipt.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.auth.LoginUser;
import org.example.dongnea.common.response.ApiResponse;
import org.example.dongnea.domain.receipt.dto.response.ReceiptVerifyResponse;
import org.example.dongnea.domain.receipt.service.ReceiptService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Receipt API", description = "영수증 인증")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/receipts")
public class ReceiptController {

    private final ReceiptService receiptService;

    @Operation(
            summary = "영수증 인증",
            description = "영수증 이미지(JPG, PNG)를 인식해 오늘 영수증인지, 중복인지, 영업 중인 매장인지 확인하고 저장합니다. "
                    + "처음 등록되는 매장이면 매장도 저장하고 isNewStore=true를 반환합니다. "
                    + "매장별 하루 첫 인증에 아이템 1개를 지급합니다. 1·3·6·9·12회차에 새 종류를 지급하며 최초 생성 시 응답까지 기다려 주세요. "
                    + "퀘스트 완료 시에는 티켓을 추가 지급합니다. signatureReward.granted=false는 당일 재방문입니다.")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ReceiptVerifyResponse>> verify(
            @LoginUser Long userId,
            @RequestPart("image") MultipartFile image) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(receiptService.verify(userId, image)));
    }
}

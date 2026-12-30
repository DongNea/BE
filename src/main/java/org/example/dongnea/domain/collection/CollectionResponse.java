package org.example.dongnea.domain.collection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

public final class CollectionResponse {
    private CollectionResponse() {}

    public enum Source { ALL, SIGNATURE, CUSTOM, GACHA }
    public enum Order { LATEST, OLDEST }

    public record Card(
            @Schema(description = "아이템 ID", example = "12") long itemId,
            @Schema(description = "아이템 이름", example = "핑크 체크 침대") String name,
            @Schema(description = "아이템 이미지 URL") String imageUrl,
            @Schema(description = "아이템 분류", example = "FURNITURE") String category,
            @Schema(description = "아이템 유형 SIGNATURE 또는 CUSTOM", example = "SIGNATURE") String itemType,
            @Schema(description = "연결된 매장명. 매장이 없으면 null") String storeName,
            @Schema(description = "최초 획득 일시") LocalDateTime firstAcquiredAt,
            @Schema(description = "가장 최근 획득 일시") LocalDateTime lastAcquiredAt,
            @Schema(description = "최초 획득 후 24시간 이내 여부", example = "true") boolean isNew
    ) {}

    public record Summary(
            @Schema(description = "보유한 활성 아이템 종류 수", example = "18") long collectedCount,
            @Schema(description = "전체 수집 대상 종류 수", example = "30") long totalCount,
            @Schema(description = "수집률(%), 소수점 둘째 자리까지 반올림", example = "60.0") double progressRate
    ) {}

    public record StoreInfo(
            @Schema(description = "매장 ID", example = "3") long storeId,
            @Schema(description = "매장명", example = "프린 샌드위치") String name,
            @Schema(description = "매장 주소") String address
    ) {}

    public record Visits(
            @Schema(description = "해당 매장에서 본인이 인증한 영수증 수", example = "3") long visitCount,
            @Schema(description = "마지막 인증 영수증의 결제 일시. 방문 기록이 없으면 null") LocalDateTime lastVisitedAt
    ) {}

    public record Detail(
            @Schema(description = "아이템 ID", example = "12") long itemId,
            @Schema(description = "아이템 이름", example = "핑크 체크 침대") String name,
            @Schema(description = "아이템 이미지 URL") String imageUrl,
            @Schema(description = "아이템 분류", example = "FURNITURE") String category,
            @Schema(description = "아이템 유형 SIGNATURE 또는 CUSTOM", example = "SIGNATURE") String itemType,
            @Schema(description = "아이템 설명") String description,
            @Schema(description = "아이템과 연결된 매장 정보") StoreInfo store,
            @Schema(description = "최초 획득 일시") LocalDateTime firstAcquiredAt,
            @Schema(description = "중복 획득을 포함한 보유 수량", example = "2") long ownedCount,
            @Schema(description = "본인의 매장 방문 기록") Visits visits,
            @Schema(description = "매장 전체 리뷰에서 자주 등장한 키워드 최대 3개") List<String> reviewKeywords
    ) {}
}

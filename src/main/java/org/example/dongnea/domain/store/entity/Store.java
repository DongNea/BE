package org.example.dongnea.domain.store.entity;

import jakarta.persistence.*;
import lombok.*;
import org.example.dongnea.common.entity.BaseEntity;
import org.example.dongnea.domain.store.enums.StoreCategory;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "store")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder(access = AccessLevel.PRIVATE)
public class Store extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "store_id")
    private Long id;

    // 외부 장소 식별자
    @Column(name = "external_place_id", unique = true, length = 255)
    private String externalPlaceId;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    // 카카오맵 카테고리가 없거나 StoreCategory에 없는 업종이면 null
    @Enumerated(EnumType.STRING)
    @Column(name = "category")
    private StoreCategory category;

    @Column(name = "address", nullable = false, length = 255)
    private String address;

    // 위도
    @Column(name = "latitude", nullable = false, precision = 10, scale = 7)
    private BigDecimal latitude;

    // 경도
    @Column(name = "longitude", nullable = false, precision = 10, scale = 7)
    private BigDecimal longitude;

    // 영업 시간
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "opening_hours")
    private Map<String, Object> openingHours;

    // 매장 이미지
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "image_urls")
    private List<String> imageUrls;

    // 매장 아이콘 (아직 만들지 않았으면 null)
    @Column(name = "icon_url", length = 2048)
    private String iconUrl;

    public void initializeIcon(String url) {
        if (iconUrl == null || iconUrl.isBlank()) iconUrl = url;
    }

    // 광고 여부
    @Column(name = "is_sponsored", nullable = false)
    private boolean sponsored;

    public static Store create(String externalPlaceId, String name, StoreCategory category,
                               String address, BigDecimal latitude, BigDecimal longitude,
                               Map<String, Object> openingHours, List<String> imageUrls) {
        return Store.builder()
                .externalPlaceId(externalPlaceId)
                .name(name)
                .category(category)
                .address(address)
                .latitude(latitude)
                .longitude(longitude)
                .openingHours(openingHours)
                .imageUrls(imageUrls)
                .sponsored(false)
                .build();
    }
}

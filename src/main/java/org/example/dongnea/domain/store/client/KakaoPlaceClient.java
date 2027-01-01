package org.example.dongnea.domain.store.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.store.exception.StoreErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import java.util.Set;

// 카카오 로컬 API로 매장을 검색
@Slf4j
@Component
public class KakaoPlaceClient {

    private static final int SEARCH_RADIUS_METERS = 500;
    // 카카오가 허용하는 최대 반경
    private static final int MAX_RADIUS_METERS = 20_000;
    // 지하철역, 학교, 어린이집, 공공기관, 주차장
    private static final Set<String> NON_STORE_CODES = Set.of("SW8", "SC4", "PS3", "PO3", "PK6");

    private final RestClient restClient;

    public KakaoPlaceClient(RestClient.Builder builder, @Value("${kakao.rest-api-key}") String apiKey) {
        this.restClient = builder
                .baseUrl("https://dapi.kakao.com")
                .defaultHeader("Authorization", "KakaoAK " + apiKey)
                .build();
    }

    // 주소를 좌표로 바꾼 뒤, 그 근처에서 이름이 맞는 가장 가까운 매장을 찾음
    public Optional<KakaoPlace> findStore(String address, String storeName) {
        String target = normalize(storeName);
        if (target.isEmpty()) {
            return Optional.empty();
        }

        try {
            List<Document> addresses = documents(restClient.get()
                    .uri("/v2/local/search/address.json?query={query}", address)
                    .retrieve()
                    .body(SearchResponse.class));
            if (addresses.isEmpty()) {
                return Optional.empty();
            }

            Document location = addresses.get(0);
            List<Document> places = documents(restClient.get()
                    .uri("/v2/local/search/keyword.json?query={query}&x={x}&y={y}&radius={radius}&sort=distance",
                            storeName, location.x(), location.y(), SEARCH_RADIUS_METERS)
                    .retrieve()
                    .body(SearchResponse.class));

            return places.stream()
                    .filter(place -> isSameName(target, normalize(place.placeName())))
                    .findFirst()
                    .map(KakaoPlaceClient::toPlace);
        } catch (RestClientException e) {
            log.error("카카오 매장 검색 실패", e);
            throw new CustomException(StoreErrorCode.STORE_CHECK_FAILED);
        }
    }

    // 지점 주변에서 해당 카테고리의 매장을 가까운 순으로 최대 15곳 검색
    public List<KakaoPlace> findNearby(KakaoCategory category, double latitude, double longitude, int radiusMeters) {
        try {
            return documents(restClient.get()
                    .uri("/v2/local/search/category.json?category_group_code={code}&x={x}&y={y}&radius={radius}&sort=distance",
                            category.getCode(), longitude, latitude, radiusMeters)
                    .retrieve()
                    .body(SearchResponse.class))
                    .stream().map(KakaoPlaceClient::toPlace).toList();
        } catch (RestClientException e) {
            log.error("카카오 주변 매장 검색 실패", e);
            throw new CustomException(StoreErrorCode.STORE_CHECK_FAILED);
        }
    }

    // 현재 위치 주변에서 검색어에 맞는 매장을 가까운 순으로 최대 15곳 검색
    public List<KakaoPlace> searchStores(String keyword, double latitude, double longitude) {
        try {
            return documents(restClient.get()
                    .uri("/v2/local/search/keyword.json?query={query}&x={x}&y={y}&radius={radius}&sort=distance",
                            keyword, longitude, latitude, MAX_RADIUS_METERS)
                    .retrieve()
                    .body(SearchResponse.class))
                    .stream()
                    .filter(place -> place.categoryGroupCode() == null
                            || !NON_STORE_CODES.contains(place.categoryGroupCode()))
                    .map(KakaoPlaceClient::toPlace).toList();
        } catch (RestClientException e) {
            log.error("카카오 검색어 매장 검색 실패", e);
            throw new CustomException(StoreErrorCode.STORE_CHECK_FAILED);
        }
    }

    private static List<Document> documents(SearchResponse response) {
        return response == null || response.documents() == null ? List.of() : response.documents();
    }

    // 지점명 유무 차이를 감안해 한쪽이 다른 쪽을 포함하면 같은 매장으로 봄
    private static boolean isSameName(String target, String placeName) {
        return !placeName.isEmpty() && (placeName.contains(target) || target.contains(placeName));
    }

    private static String normalize(String name) {
        return name == null ? "" : name
                .replaceAll("\\(주\\)|㈜|주식회사", "")
                .replaceAll("\\s+", "")
                .toLowerCase();
    }

    private static KakaoPlace toPlace(Document place) {
        String address = place.roadAddressName() == null || place.roadAddressName().isBlank()
                ? place.addressName()
                : place.roadAddressName();

        return new KakaoPlace(place.id(), place.placeName(), KakaoCategory.toStoreCategory(place.categoryGroupCode()), address,
                new BigDecimal(place.y()).setScale(7, RoundingMode.HALF_UP),
                new BigDecimal(place.x()).setScale(7, RoundingMode.HALF_UP));
    }

    private record SearchResponse(List<Document> documents) {
    }

    // x는 경도, y는 위도
    private record Document(
            String id,
            @JsonProperty("place_name") String placeName,
            @JsonProperty("category_group_code") String categoryGroupCode,
            @JsonProperty("road_address_name") String roadAddressName,
            @JsonProperty("address_name") String addressName,
            String x,
            String y
    ) {
    }
}

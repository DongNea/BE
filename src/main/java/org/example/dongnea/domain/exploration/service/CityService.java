package org.example.dongnea.domain.exploration.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.domain.exploration.dto.response.VisitedCityResponse;
import org.example.dongnea.domain.receipt.repository.ReceiptRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

// 매장 주소에서 시/군을 구함. 예) 서울, 경기 수원시
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CityService {

    // 정식 이름의 뒷부분을 뗀 뒤에도 짧은 이름과 다른 곳, 2026년 통합 전의 이름
    private static final Map<String, String> PROVINCE_ALIASES = Map.of(
            "충청북", "충북", "충청남", "충남", "전라북", "전북", "경상북", "경북", "경상남", "경남",
            "전라남", "전남광주", "전남", "전남광주", "광주", "전남광주");

    // 안에 군이 있어도 하나의 지역으로 묶는 곳
    private static final Set<String> METROPOLITAN_CITIES = Set.of("서울", "부산", "대구", "인천", "대전", "울산", "세종");

    // 시/군 이름만으로는 헷갈려 도 이름을 함께 표시하는 곳
    private static final Set<String> AMBIGUOUS_NAMES = Set.of("고성군", "광주시");

    private final ReceiptRepository receiptRepository;

    // 인증한 영수증이 있는 시/군. 많이 방문한 순
    public List<VisitedCityResponse> getVisitedCities(Long userId) {
        return receiptRepository.findStoreAddresses(userId).stream()
                .collect(Collectors.groupingBy(CityService::cityOf, Collectors.counting()))
                .entrySet().stream()
                .map(entry -> new VisitedCityResponse(entry.getKey(), displayName(entry.getKey()), entry.getValue()))
                .sorted(Comparator.comparingLong(VisitedCityResponse::visitCount).reversed()
                        .thenComparing(VisitedCityResponse::city))
                .toList();
    }

    // 주소가 고른 시/군 중 한 곳에 있는지 확인하는 조건. 고르지 않았으면 전체 지역
    static Predicate<String> addressFilter(List<String> cities) {
        if (cities == null || cities.isEmpty()) {
            return address -> true;
        }
        Set<String> selected = Set.copyOf(cities);
        return address -> selected.contains(cityOf(address));
    }

    private static String cityOf(String address) {
        String[] words = address.strip().split("\\s+");
        String province = shortName(words[0]);
        boolean hasCity = !METROPOLITAN_CITIES.contains(province)
                && words.length > 1 && words[1].matches(".+[시군]");
        return hasCity ? province + " " + words[1] : province;
    }

    // '강원특별자치도', '강원도', '강원'을 모두 '강원'으로 맞춤
    private static String shortName(String province) {
        String name = province.replaceFirst("(특별자치시|특별자치도|통합특별시|특별시|광역시|도)$", "");
        return PROVINCE_ALIASES.getOrDefault(name, name);
    }

    private static String displayName(String city) {
        // 시/군이 없는 전남광주 주소(동구, 서구 등)가 옛 광주광역시
        if (city.equals("전남광주")) {
            return "광주";
        }
        String[] words = city.split(" ");
        String name = words[words.length - 1];
        return AMBIGUOUS_NAMES.contains(name) ? name + "(" + words[0] + ")" : name;
    }
}

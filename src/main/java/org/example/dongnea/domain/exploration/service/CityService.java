package org.example.dongnea.domain.exploration.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.response.ErrorCode;
import org.example.dongnea.domain.exploration.dto.response.CityResponse;
import org.example.dongnea.domain.exploration.entity.City;
import org.example.dongnea.domain.exploration.repository.CityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CityService {

    // 정식 이름의 뒷부분을 뗀 뒤에도 짧은 이름과 다른 곳, 2026년 통합 전의 이름
    private static final Map<String, String> PROVINCE_ALIASES = Map.of(
            "충청북", "충북", "충청남", "충남", "전라북", "전북", "경상북", "경북", "경상남", "경남",
            "전라남", "전남광주", "전남", "전남광주", "광주", "전남광주");

    private final CityRepository cityRepository;

    public List<CityResponse> getCities() {
        return cityRepository.findAllByOrderByIdAsc().stream().map(CityResponse::from).toList();
    }

    // 주소가 해당 시/군에 있는지 확인하는 조건. cityId가 없으면 전체 지역
    Predicate<String> addressFilter(Long cityId) {
        if (cityId == null) {
            return address -> true;
        }
        Map<String, Long> cityIds = cityRepository.findAll().stream()
                .collect(Collectors.toMap(City::getAddressPrefix, City::getId));
        if (!cityIds.containsValue(cityId)) {
            throw new CustomException(ErrorCode.NOT_FOUND, "존재하지 않는 지역입니다.");
        }
        return address -> cityId.equals(findCityId(cityIds, address));
    }

    // '경기 수원시'처럼 시/군까지 일치하는 곳을 먼저 찾고, 없으면 '서울'처럼 시/도만 비교
    private static Long findCityId(Map<String, Long> cityIds, String address) {
        String[] words = address.strip().split("\\s+");
        String province = shortName(words[0]);
        Long cityId = words.length < 2 ? null : cityIds.get(province + " " + words[1]);
        return cityId == null ? cityIds.get(province) : cityId;
    }

    // '강원특별자치도', '강원도', '강원'을 모두 '강원'으로 맞춤
    private static String shortName(String province) {
        String name = province.replaceFirst("(특별자치시|특별자치도|통합특별시|특별시|광역시|도)$", "");
        return PROVINCE_ALIASES.getOrDefault(name, name);
    }
}

package org.example.dongnea.domain.exploration.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.domain.exploration.entity.City;
import org.example.dongnea.domain.exploration.repository.CityRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// 서버를 시작할 때 city 테이블에 없는 시/군만 저장. 광역시 안의 군은 광역시에 포함
@Component
@RequiredArgsConstructor
public class CitySeeder implements ApplicationRunner {

    // 이름이 같거나 헷갈리는 곳은 도 이름을 함께 표시
    private static final Set<String> AMBIGUOUS_NAMES = Set.of("고성군", "광주시");

    private static final List<Map.Entry<String, String>> PROVINCES = List.of(
            Map.entry("경기", "가평군 고양시 과천시 광명시 광주시 구리시 군포시 김포시 남양주시 동두천시 부천시 성남시 수원시 시흥시 "
                    + "안산시 안성시 안양시 양주시 양평군 여주시 연천군 오산시 용인시 의왕시 의정부시 이천시 파주시 평택시 포천시 하남시 화성시"),
            Map.entry("강원", "강릉시 고성군 동해시 삼척시 속초시 양구군 양양군 영월군 원주시 인제군 정선군 철원군 춘천시 태백시 "
                    + "평창군 홍천군 화천군 횡성군"),
            Map.entry("충북", "괴산군 단양군 보은군 영동군 옥천군 음성군 제천시 증평군 진천군 청주시 충주시"),
            Map.entry("충남", "계룡시 공주시 금산군 논산시 당진시 보령시 부여군 서산시 서천군 아산시 예산군 천안시 청양군 태안군 홍성군"),
            Map.entry("전북", "고창군 군산시 김제시 남원시 무주군 부안군 순창군 완주군 익산시 임실군 장수군 전주시 정읍시 진안군"),
            Map.entry("전남광주", "강진군 고흥군 곡성군 광양시 구례군 나주시 담양군 목포시 무안군 보성군 순천시 신안군 여수시 영광군 "
                    + "영암군 완도군 장성군 장흥군 진도군 함평군 해남군 화순군"),
            Map.entry("경북", "경산시 경주시 고령군 구미시 김천시 문경시 봉화군 상주시 성주군 안동시 영덕군 영양군 영주시 영천시 "
                    + "예천군 울릉군 울진군 의성군 청도군 청송군 칠곡군 포항시"),
            Map.entry("경남", "거제시 거창군 고성군 김해시 남해군 밀양시 사천시 산청군 양산시 의령군 진주시 창녕군 창원시 통영시 "
                    + "하동군 함안군 함양군 합천군"),
            Map.entry("제주", "서귀포시 제주시"));

    private final CityRepository cityRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Set<String> saved = cityRepository.findAll().stream().map(City::getAddressPrefix).collect(Collectors.toSet());
        cityRepository.saveAll(cities().stream()
                .filter(city -> !saved.contains(city.getAddressPrefix()))
                .toList());
    }

    private static List<City> cities() {
        List<City> cities = new ArrayList<>();
        for (String name : List.of("서울", "부산", "대구", "인천")) {
            cities.add(City.create(name, name));
        }
        // 2026년 7월에 전남과 통합. 시/군이 없는 전남광주 주소(동구, 서구 등)가 옛 광주광역시
        cities.add(City.create("광주", "전남광주"));
        for (String name : List.of("대전", "울산", "세종")) {
            cities.add(City.create(name, name));
        }
        PROVINCES.forEach(province -> {
            for (String name : province.getValue().split(" ")) {
                String displayName = AMBIGUOUS_NAMES.contains(name) ? name + "(" + province.getKey() + ")" : name;
                cities.add(City.create(displayName, province.getKey() + " " + name));
            }
        });
        return cities;
    }
}

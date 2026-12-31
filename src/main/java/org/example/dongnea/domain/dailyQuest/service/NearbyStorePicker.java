package org.example.dongnea.domain.dailyQuest.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.domain.store.client.KakaoCategory;
import org.example.dongnea.domain.store.client.KakaoPlace;
import org.example.dongnea.domain.store.client.KakaoPlaceClient;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

// 사용자 주변 매장을 카카오맵에서 무작위로 고름
@Component
@RequiredArgsConstructor
public class NearbyStorePicker {

    static final int RADIUS_METERS = 2000;

    private static final int RANDOM_POINTS = 2;
    private static final int POINT_RADIUS_METERS = 500;
    private static final double METERS_PER_DEGREE = 111_320;

    private final KakaoPlaceClient kakaoPlaceClient;

    public List<KakaoPlace> pick(double latitude, double longitude, int count) {
        Map<String, KakaoPlace> candidates = new LinkedHashMap<>();

        // 카카오는 한 번에 일부 매장만 주므로, 반경 안의 무작위 지점에서 검색해 특정 매장에 쏠리지 않게 함
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < RANDOM_POINTS; i++) {
            double distance = RADIUS_METERS * Math.sqrt(random.nextDouble());
            double angle = random.nextDouble(2 * Math.PI);
            double pointLatitude = latitude + distance * Math.sin(angle) / METERS_PER_DEGREE;
            double pointLongitude = longitude
                    + distance * Math.cos(angle) / (METERS_PER_DEGREE * Math.cos(Math.toRadians(latitude)));
            search(candidates, pointLatitude, pointLongitude, POINT_RADIUS_METERS, latitude, longitude);
        }

        // 매장이 드문 지역이면 반경 전체에서 다시 검색
        if (candidates.size() < count) {
            search(candidates, latitude, longitude, RADIUS_METERS, latitude, longitude);
        }

        List<KakaoPlace> places = new ArrayList<>(candidates.values());
        Collections.shuffle(places);
        return places.stream().limit(count).toList();
    }

    private void search(Map<String, KakaoPlace> candidates, double pointLatitude, double pointLongitude, int radius,
                        double userLatitude, double userLongitude) {
        for (KakaoCategory category : KakaoCategory.values()) {
            kakaoPlaceClient.findNearby(category, pointLatitude, pointLongitude, radius).stream()
                    .filter(place -> distanceMeters(userLatitude, userLongitude,
                            place.latitude().doubleValue(), place.longitude().doubleValue()) <= RADIUS_METERS)
                    .forEach(place -> candidates.putIfAbsent(place.id(), place));
        }
    }

    // 2km 정도의 짧은 거리라 평면으로 계산해도 충분함
    static double distanceMeters(double lat1, double lon1, double lat2, double lon2) {
        double dy = (lat2 - lat1) * METERS_PER_DEGREE;
        double dx = (lon2 - lon1) * METERS_PER_DEGREE * Math.cos(Math.toRadians((lat1 + lat2) / 2));
        return Math.hypot(dx, dy);
    }
}

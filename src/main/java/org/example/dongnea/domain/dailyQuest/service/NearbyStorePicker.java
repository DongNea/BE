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

    private static final int BASE_RADIUS = 1500;
    private static final List<Integer> SEARCH_RADII = List.of(BASE_RADIUS, 2000, 3000, 5000, 10000, 20000);

    private static final int RANDOM_POINTS = 2;
    private static final int POINT_RADIUS_METERS = 500;
    private static final double METERS_PER_DEGREE = 111_320;

    private final KakaoPlaceClient kakaoPlaceClient;

    public List<KakaoPlace> pick(double latitude, double longitude, int count) {
        Map<String, KakaoPlace> candidates = new LinkedHashMap<>();

        // 카카오는 한 번에 일부 매장만 주므로, 반경 안의 무작위 지점에서 검색해 특정 매장에 쏠리지 않게 함
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < RANDOM_POINTS; i++) {
            double distance = BASE_RADIUS * Math.sqrt(random.nextDouble());
            double angle = random.nextDouble(2 * Math.PI);
            double pointLatitude = latitude + distance * Math.sin(angle) / METERS_PER_DEGREE;
            double pointLongitude = longitude
                    + distance * Math.cos(angle) / (METERS_PER_DEGREE * Math.cos(Math.toRadians(latitude)));
            search(candidates, pointLatitude, pointLongitude, POINT_RADIUS_METERS, latitude, longitude, BASE_RADIUS);
        }

        // 이전 반경에서 찾은 매장은 유지하고, 마지막 반경의 후보만 무작위로 추린다.
        List<KakaoPlace> selected = new ArrayList<>();
        for (int radius : SEARCH_RADII) {
            if (candidates.size() < count) {
                search(candidates, latitude, longitude, radius, latitude, longitude, radius);
            }
            List<KakaoPlace> added = new ArrayList<>(candidates.values());
            added.removeAll(selected);
            Collections.shuffle(added);
            selected.addAll(added.subList(0, Math.min(count - selected.size(), added.size())));
            if (selected.size() == count) break;
        }
        return selected;
    }

    private void search(Map<String, KakaoPlace> candidates, double pointLatitude, double pointLongitude, int radius,
                        double userLatitude, double userLongitude, int maxDistance) {
        for (KakaoCategory category : KakaoCategory.values()) {
            kakaoPlaceClient.findNearby(category, pointLatitude, pointLongitude, radius).stream()
                    .filter(place -> distanceMeters(userLatitude, userLongitude,
                            place.latitude().doubleValue(), place.longitude().doubleValue()) <= maxDistance)
                    .forEach(place -> candidates.putIfAbsent(place.id(), place));
        }
    }

    // 사용자 기준 직선 거리 근사값(m)
    public static double distanceMeters(double lat1, double lon1, double lat2, double lon2) {
        double dy = (lat2 - lat1) * METERS_PER_DEGREE;
        double dx = (lon2 - lon1) * METERS_PER_DEGREE * Math.cos(Math.toRadians((lat1 + lat2) / 2));
        return Math.hypot(dx, dy);
    }
}

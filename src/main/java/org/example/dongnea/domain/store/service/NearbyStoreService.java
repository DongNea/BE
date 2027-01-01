package org.example.dongnea.domain.store.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.domain.dailyQuest.service.NearbyStorePicker;
import org.example.dongnea.domain.item.entity.UserItem.AcquisitionType;
import org.example.dongnea.domain.store.dto.response.NearbyStoreResponse;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.store.repository.StoreRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

// 동네지도에 표시할 현재 위치 주변의 매장 아이콘
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NearbyStoreService {

    private static final int RADIUS_METERS = 500;
    // 반경이 들어가는 사각형을 DB에서 먼저 찾을 때 사용. 오차로 빠지는 매장이 없도록 실제(약 111,320m)보다 작게 잡음
    private static final double METERS_PER_DEGREE = 110_000;

    private final StoreRepository storeRepository;

    public List<NearbyStoreResponse> getNearbyStores(Long userId, double latitude, double longitude) {
        double latitudeRange = RADIUS_METERS / METERS_PER_DEGREE;
        double longitudeRange = Math.min(180,
                latitudeRange / Math.max(Math.cos(Math.toRadians(latitude)), 1e-6));
        List<Store> stores = storeRepository.findWithIconInArea(
                BigDecimal.valueOf(latitude - latitudeRange), BigDecimal.valueOf(latitude + latitudeRange),
                BigDecimal.valueOf(longitude - longitudeRange), BigDecimal.valueOf(longitude + longitudeRange));
        if (stores.isEmpty()) {
            return List.of();
        }

        Set<Long> visitedStoreIds = storeRepository.findAcquiredStoreIds(
                userId, AcquisitionType.RECEIPT, stores.stream().map(Store::getId).toList());
        return stores.stream()
                .map(store -> NearbyStoreResponse.of(store, visitedStoreIds.contains(store.getId()),
                        NearbyStorePicker.distanceMeters(latitude, longitude,
                                store.getLatitude().doubleValue(), store.getLongitude().doubleValue())))
                .filter(store -> store.distance() <= RADIUS_METERS)
                .sorted(Comparator.comparingInt(NearbyStoreResponse::distance)
                        .thenComparing(NearbyStoreResponse::storeId))
                .toList();
    }
}

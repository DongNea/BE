package org.example.dongnea.domain.store.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.item.entity.UserItem.AcquisitionType;
import org.example.dongnea.domain.store.client.KakaoPlace;
import org.example.dongnea.domain.store.dto.response.StoreInfoResponse;
import org.example.dongnea.domain.store.entity.Store;
import org.example.dongnea.domain.store.exception.StoreErrorCode;
import org.example.dongnea.domain.store.repository.StoreRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

// 동네지도 하단에 보여줄 매장 정보
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StoreInfoService {

    private final StoreRepository storeRepository;

    public StoreInfoResponse getStore(Long userId, Long storeId) {
        Store store = storeRepository.findById(storeId)
                .orElseThrow(() -> new CustomException(StoreErrorCode.STORE_NOT_FOUND));
        return toResponses(userId, List.of(store)).get(0);
    }

    // 이미 저장된 매장은 그대로 쓰고, 처음 보는 매장만 저장. 순서는 places와 같음
    @Transactional
    public List<StoreInfoResponse> findOrSave(Long userId, List<KakaoPlace> places) {
        Map<String, Store> saved = storeRepository
                .findAllByExternalPlaceIdIn(places.stream().map(KakaoPlace::id).toList()).stream()
                .collect(Collectors.toMap(Store::getExternalPlaceId, Function.identity()));
        List<Store> stores = places.stream()
                .map(place -> saved.computeIfAbsent(place.id(), id -> storeRepository.save(Store.create(
                        id, place.name(), place.category(), place.address(),
                        place.latitude(), place.longitude(), null, null))))
                .toList();
        return toResponses(userId, stores);
    }

    private List<StoreInfoResponse> toResponses(Long userId, List<Store> stores) {
        Set<Long> visitedStoreIds = storeRepository.findAcquiredStoreIds(
                userId, AcquisitionType.RECEIPT, stores.stream().map(Store::getId).toList());
        return stores.stream()
                .map(store -> StoreInfoResponse.of(store, visitedStoreIds.contains(store.getId())))
                .toList();
    }
}

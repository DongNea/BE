package org.example.dongnea.domain.store.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.domain.store.client.KakaoPlace;
import org.example.dongnea.domain.store.client.KakaoPlaceClient;
import org.example.dongnea.domain.store.dto.response.StoreInfoResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;

// 동네지도의 매장 검색. 카카오맵 호출이 트랜잭션에 묶이지 않도록 분리
@Service
@RequiredArgsConstructor
public class StoreSearchService {

    private final KakaoPlaceClient kakaoPlaceClient;
    private final StoreInfoService storeInfoService;

    public List<StoreInfoResponse> search(Long userId, String keyword, double latitude, double longitude) {
        List<KakaoPlace> places = kakaoPlaceClient.searchStores(keyword.strip(), latitude, longitude);
        if (places.isEmpty()) {
            return List.of();
        }
        try {
            return storeInfoService.findOrSave(userId, places);
        } catch (DataIntegrityViolationException e) {
            // 다른 사용자가 같은 매장을 먼저 저장한 경우. 다시 실행하면 저장된 매장을 사용함
            return storeInfoService.findOrSave(userId, places);
        }
    }
}

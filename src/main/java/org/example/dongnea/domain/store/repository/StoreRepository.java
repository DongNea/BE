package org.example.dongnea.domain.store.repository;

import org.example.dongnea.domain.item.entity.UserItem.AcquisitionType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.example.dongnea.domain.store.entity.Store;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface StoreRepository extends JpaRepository<Store, Long> {
    Optional<Store> findByExternalPlaceId(String externalPlaceId);

    List<Store> findAllByExternalPlaceIdIn(List<String> externalPlaceIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Store> findLockedById(Long id);

    // 사각형 범위 안에서 아이콘이 만들어진 매장
    @Query("select s from Store s where s.iconUrl is not null and s.iconUrl <> '' "
            + "and s.latitude between :minLatitude and :maxLatitude "
            + "and s.longitude between :minLongitude and :maxLongitude")
    List<Store> findWithIconInArea(@Param("minLatitude") BigDecimal minLatitude,
                                   @Param("maxLatitude") BigDecimal maxLatitude,
                                   @Param("minLongitude") BigDecimal minLongitude,
                                   @Param("maxLongitude") BigDecimal maxLongitude);

    // storeIds 중 사용자가 해당 경로로 아이템을 얻은 매장
    @Query("select distinct u.item.store.id from UserItem u where u.user.id = :userId "
            + "and u.acquisitionType = :type and u.item.store.id in :storeIds")
    Set<Long> findAcquiredStoreIds(@Param("userId") Long userId, @Param("type") AcquisitionType type,
                                   @Param("storeIds") List<Long> storeIds);
}

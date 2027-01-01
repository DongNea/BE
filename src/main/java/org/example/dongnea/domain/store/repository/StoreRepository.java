package org.example.dongnea.domain.store.repository;

import org.example.dongnea.domain.store.entity.Store;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface StoreRepository extends JpaRepository<Store, Long> {
    Optional<Store> findByExternalPlaceId(String externalPlaceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Store> findLockedById(Long id);
}

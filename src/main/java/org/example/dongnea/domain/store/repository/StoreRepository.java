package org.example.dongnea.domain.store.repository;

import org.example.dongnea.domain.store.entity.Store;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StoreRepository extends JpaRepository<Store, Long> {
    Optional<Store> findByExternalPlaceId(String externalPlaceId);
}

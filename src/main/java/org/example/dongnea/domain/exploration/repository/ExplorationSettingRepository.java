package org.example.dongnea.domain.exploration.repository;

import org.example.dongnea.domain.exploration.entity.ExplorationSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ExplorationSettingRepository extends JpaRepository<ExplorationSetting, Long> {

    Optional<ExplorationSetting> findByUserId(Long userId);
}

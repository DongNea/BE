package org.example.dongnea.domain.exploration.repository;

import org.example.dongnea.domain.exploration.entity.City;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CityRepository extends JpaRepository<City, Long> {

    List<City> findAllByOrderByIdAsc();

    Optional<City> findByAddressPrefix(String addressPrefix);
}

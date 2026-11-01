package com.floodrescue.supply.repository;

import com.floodrescue.supply.domain.model.Depot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA Repository for Depot entities.
 */
@Repository
public interface DepotRepository extends JpaRepository<Depot, Long> {

    List<Depot> findByActiveTrue();

    Optional<Depot> findByDepotName(String depotName);

    List<Depot> findByZoneZoneId(Integer zoneId);
}


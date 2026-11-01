package com.floodrescue.repository;

import com.floodrescue.model.Zone;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for predefined flood zones.
 * Extends JpaRepository (no JdbcTemplate / manual SQL).
 */
@Repository
public interface ZoneRepository extends JpaRepository<Zone, Integer> {
    Optional<Zone> findByZoneName(String zoneName);
}

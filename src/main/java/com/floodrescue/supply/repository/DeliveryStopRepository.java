package com.floodrescue.supply.repository;

import com.floodrescue.supply.domain.enums.DeliveryStopStatus;
import com.floodrescue.supply.domain.model.DeliveryStop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA Repository for DeliveryStop records.
 */
@Repository
public interface DeliveryStopRepository extends JpaRepository<DeliveryStop, Long> {

    List<DeliveryStop> findByDeliveryPlanPlanIdOrderByStopSequenceAsc(Long planId);

    List<DeliveryStop> findByZoneZoneId(Integer zoneId);

    List<DeliveryStop> findByStatus(DeliveryStopStatus status);
}


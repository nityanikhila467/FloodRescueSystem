package com.floodrescue.supply.repository;

import com.floodrescue.supply.domain.model.DeliveryStopAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA Repository for DeliveryStopAllocation entities.
 */
@Repository
public interface DeliveryStopAllocationRepository extends JpaRepository<DeliveryStopAllocation, Long> {

    List<DeliveryStopAllocation> findByDeliveryStopStopId(Long stopId);

    List<DeliveryStopAllocation> findByRequestId(Long requestId);
}


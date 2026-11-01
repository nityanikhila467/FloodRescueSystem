package com.floodrescue.supply.repository;

import com.floodrescue.supply.domain.model.PlanDepotAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA Repository for PlanDepotAllocation entities.
 */
@Repository
public interface PlanDepotAllocationRepository extends JpaRepository<PlanDepotAllocation, Long> {

    List<PlanDepotAllocation> findByDeliveryPlanPlanId(Long planId);

    List<PlanDepotAllocation> findByDepotDepotId(Long depotId);
}


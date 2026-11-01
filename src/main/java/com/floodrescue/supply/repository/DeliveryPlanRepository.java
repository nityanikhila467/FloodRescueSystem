package com.floodrescue.supply.repository;

import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA Repository for multi-zone DeliveryPlan records.
 */
@Repository
public interface DeliveryPlanRepository extends JpaRepository<DeliveryPlan, Long> {

    List<DeliveryPlan> findByApprovalStatus(PlanApprovalStatus approvalStatus);

    List<DeliveryPlan> findBySourceDepotDepotId(Long depotId);

    List<DeliveryPlan> findByAssignedVehicleVehicleId(Long vehicleId);

    List<DeliveryPlan> findBySplitGroupId(String splitGroupId);
}


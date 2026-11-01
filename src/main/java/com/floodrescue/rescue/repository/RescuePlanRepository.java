package com.floodrescue.rescue.repository;

import com.floodrescue.rescue.domain.enums.PlanStatus;
import com.floodrescue.rescue.domain.model.RescuePlan;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface managing candidate and approved RescuePlan entities.
 */
public interface RescuePlanRepository {

    RescuePlan save(RescuePlan plan);

    Optional<RescuePlan> findById(String planId);

    List<RescuePlan> findByRequestId(Long requestId);

    Optional<RescuePlan> findApprovedPlanByRequestId(Long requestId);

    List<RescuePlan> findByStatus(PlanStatus status);

    List<RescuePlan> findAll();
}


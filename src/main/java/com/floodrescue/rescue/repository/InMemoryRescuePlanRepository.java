package com.floodrescue.rescue.repository;

import com.floodrescue.rescue.domain.enums.PlanStatus;
import com.floodrescue.rescue.domain.model.RescuePlan;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory repository for RescuePlan entities.
 */
@Repository
public class InMemoryRescuePlanRepository implements RescuePlanRepository {

    private final Map<String, RescuePlan> storage = new ConcurrentHashMap<>();

    @Override
    public synchronized RescuePlan save(RescuePlan plan) {
        if (plan == null) {
            throw new IllegalArgumentException("RescuePlan cannot be null");
        }
        storage.put(plan.getPlanId(), plan);
        return plan;
    }

    @Override
    public Optional<RescuePlan> findById(String planId) {
        if (planId == null) return Optional.empty();
        return Optional.ofNullable(storage.get(planId));
    }

    @Override
    public List<RescuePlan> findByRequestId(Long requestId) {
        if (requestId == null) return Collections.emptyList();
        return storage.values().stream()
                .filter(p -> requestId.equals(p.getRequestId()))
                .toList();
    }

    @Override
    public Optional<RescuePlan> findApprovedPlanByRequestId(Long requestId) {
        if (requestId == null) return Optional.empty();
        return storage.values().stream()
                .filter(p -> requestId.equals(p.getRequestId()) && p.getStatus() == PlanStatus.APPROVED)
                .findFirst();
    }

    @Override
    public List<RescuePlan> findByStatus(PlanStatus status) {
        if (status == null) return Collections.emptyList();
        return storage.values().stream()
                .filter(p -> p.getStatus() == status)
                .toList();
    }

    @Override
    public List<RescuePlan> findAll() {
        return Collections.unmodifiableList(new ArrayList<>(storage.values()));
    }
}


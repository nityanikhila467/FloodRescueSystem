package com.floodrescue.rescue.repository;

import com.floodrescue.rescue.domain.enums.MissionStatus;
import com.floodrescue.rescue.domain.model.RescueMission;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory repository for RescueMission entities.
 */
@Repository
public class InMemoryRescueMissionRepository implements RescueMissionRepository {

    private final Map<String, RescueMission> storage = new ConcurrentHashMap<>();

    @Override
    public synchronized RescueMission save(RescueMission mission) {
        if (mission == null) {
            throw new IllegalArgumentException("RescueMission cannot be null");
        }
        storage.put(mission.getMissionId(), mission);
        return mission;
    }

    @Override
    public Optional<RescueMission> findById(String missionId) {
        if (missionId == null) return Optional.empty();
        return Optional.ofNullable(storage.get(missionId));
    }

    @Override
    public List<RescueMission> findByRequestId(Long requestId) {
        if (requestId == null) return Collections.emptyList();
        return storage.values().stream()
                .filter(m -> requestId.equals(m.getRequestId()))
                .toList();
    }

    @Override
    public Optional<RescueMission> findByPlanId(String planId) {
        if (planId == null) return Optional.empty();
        return storage.values().stream()
                .filter(m -> planId.equals(m.getPlanId()))
                .findFirst();
    }

    @Override
    public List<RescueMission> findByStatus(MissionStatus status) {
        if (status == null) return Collections.emptyList();
        return storage.values().stream()
                .filter(m -> m.getStatus() == status)
                .toList();
    }

    @Override
    public List<RescueMission> findActiveMissions() {
        return storage.values().stream()
                .filter(m -> !m.isTerminal())
                .toList();
    }

    @Override
    public List<RescueMission> findAll() {
        return Collections.unmodifiableList(new ArrayList<>(storage.values()));
    }
}


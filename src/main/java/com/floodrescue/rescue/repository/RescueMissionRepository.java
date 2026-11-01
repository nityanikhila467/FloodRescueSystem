package com.floodrescue.rescue.repository;

import com.floodrescue.rescue.domain.enums.MissionStatus;
import com.floodrescue.rescue.domain.model.RescueMission;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface managing RescueMission entities.
 */
public interface RescueMissionRepository {

    RescueMission save(RescueMission mission);

    Optional<RescueMission> findById(String missionId);

    List<RescueMission> findByRequestId(Long requestId);

    Optional<RescueMission> findByPlanId(String planId);

    List<RescueMission> findByStatus(MissionStatus status);

    List<RescueMission> findActiveMissions();

    List<RescueMission> findAll();
}


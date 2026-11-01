package com.floodrescue.rescue.gateway;

import com.floodrescue.rescue.domain.model.RescueMission;
import com.floodrescue.rescue.domain.model.RescuePlan;

import java.util.List;
import java.util.Optional;

/**
 * Interface decoupling mission execution tracking so a shared Mission model can be plugged in seamlessly.
 */
public interface MissionGateway {

    /**
     * Creates and records a new field mission initialized from an approved RescuePlan.
     */
    RescueMission createMission(RescuePlan approvedPlan);

    /**
     * Retrieves a mission by its unique mission ID.
     */
    Optional<RescueMission> getMissionById(String missionId);

    /**
     * Retrieves all missions associated with a specific emergency request ID.
     */
    List<RescueMission> getMissionsByRequestId(Long requestId);

    /**
     * Lists all missions currently in non-terminal states (PLANNED, DISPATCHED, IN_PROGRESS, BLOCKED).
     */
    List<RescueMission> getActiveMissions();

    /**
     * Persists or updates the mission state.
     */
    RescueMission saveMission(RescueMission mission);
}


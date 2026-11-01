package com.floodrescue.rescue.gateway.impl;

import com.floodrescue.rescue.domain.model.RescueMission;
import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.gateway.MissionGateway;
import com.floodrescue.rescue.repository.RescueMissionRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adapter implementing the MissionGateway interface.
 * Connects plan approval to field mission creation and operational state management.
 */
@Component
public class RescueMissionGatewayAdapter implements MissionGateway {

    private final RescueMissionRepository missionRepository;

    public RescueMissionGatewayAdapter(RescueMissionRepository missionRepository) {
        this.missionRepository = missionRepository;
    }

    @Override
    public RescueMission createMission(RescuePlan approvedPlan) {
        if (approvedPlan == null) {
            throw new IllegalArgumentException("Approved plan cannot be null");
        }
        if (!approvedPlan.isApproved()) {
            throw new IllegalStateException("Cannot create a field mission from an unapproved plan: " + approvedPlan.getStatus());
        }

        String missionId = "MSN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        RescueMission mission = new RescueMission(
                missionId,
                approvedPlan.getPlanId(),
                approvedPlan.getRequestId(),
                "CORR-" + approvedPlan.getRequestId()
        );
        return missionRepository.save(mission);
    }

    @Override
    public Optional<RescueMission> getMissionById(String missionId) {
        return missionRepository.findById(missionId);
    }

    @Override
    public List<RescueMission> getMissionsByRequestId(Long requestId) {
        return missionRepository.findByRequestId(requestId);
    }

    @Override
    public List<RescueMission> getActiveMissions() {
        return missionRepository.findActiveMissions();
    }

    @Override
    public RescueMission saveMission(RescueMission mission) {
        return missionRepository.save(mission);
    }
}


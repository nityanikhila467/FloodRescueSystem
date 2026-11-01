package com.floodrescue.rescue.service.impl;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.RescueRequest;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.rescue.domain.enums.EvacuationOutcomeType;
import com.floodrescue.rescue.domain.model.EvacuationRecord;
import com.floodrescue.rescue.domain.model.RescueMission;
import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.domain.model.Shelter;
import com.floodrescue.rescue.gateway.MissionGateway;
import com.floodrescue.rescue.gateway.RequestGateway;
import com.floodrescue.rescue.gateway.ResourceGateway;
import com.floodrescue.rescue.gateway.ShelterGateway;
import com.floodrescue.rescue.repository.EvacuationRecordRepository;
import com.floodrescue.rescue.repository.RescuePlanRepository;
import com.floodrescue.rescue.service.RescueMissionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Service implementation for managing RescueMission execution milestones and outcomes.
 */
@Service
public class RescueMissionServiceImpl implements RescueMissionService {

    private static final Logger log = LoggerFactory.getLogger(RescueMissionServiceImpl.class);

    private final MissionGateway missionGateway;
    private final RescuePlanRepository planRepository;
    private final RequestGateway requestGateway;
    private final ResourceGateway resourceGateway;
    private final ShelterGateway shelterGateway;
    private final EvacuationRecordRepository evacuationRecordRepository;

    public RescueMissionServiceImpl(MissionGateway missionGateway,
                                   RescuePlanRepository planRepository,
                                   RequestGateway requestGateway,
                                   ResourceGateway resourceGateway,
                                   ShelterGateway shelterGateway,
                                   EvacuationRecordRepository evacuationRecordRepository) {
        this.missionGateway = missionGateway;
        this.planRepository = planRepository;
        this.requestGateway = requestGateway;
        this.resourceGateway = resourceGateway;
        this.shelterGateway = shelterGateway;
        this.evacuationRecordRepository = evacuationRecordRepository;
    }

    @Override
    public Optional<RescueMission> getMissionById(String missionId) {
        return missionGateway.getMissionById(missionId);
    }

    @Override
    public List<RescueMission> getMissionsByRequestId(Long requestId) {
        return missionGateway.getMissionsByRequestId(requestId);
    }

    @Override
    public List<RescueMission> getActiveMissions() {
        return missionGateway.getActiveMissions();
    }

    @Override
    public synchronized RescueMission dispatchMission(String missionId, String actor) {
        RescueMission mission = requireMission(missionId);
        mission.dispatch(actor);
        RescueMission saved = missionGateway.saveMission(mission);

        // Synchronize request status: ASSIGNED
        requestGateway.transitionRequestStatus(
                mission.getRequestId(),
                RequestStatus.ASSIGNED,
                actor,
                "Units dispatched under Mission " + missionId
        );

        log.info("Dispatched Mission {} for Request #{}", missionId, mission.getRequestId());
        return saved;
    }

    @Override
    public synchronized RescueMission arriveAtScene(String missionId, String actor) {
        RescueMission mission = requireMission(missionId);
        mission.arriveAtScene(actor);
        RescueMission saved = missionGateway.saveMission(mission);

        // Synchronize request status: IN_PROGRESS
        requestGateway.transitionRequestStatus(
                mission.getRequestId(),
                RequestStatus.IN_PROGRESS,
                actor,
                "Rescue units on scene under Mission " + missionId
        );

        log.info("Mission {} arrived on scene for Request #{}", missionId, mission.getRequestId());
        return saved;
    }

    @Override
    public synchronized RescueMission startEvacuation(String missionId, String actor) {
        RescueMission mission = requireMission(missionId);
        mission.startEvacuation(actor);
        return missionGateway.saveMission(mission);
    }

    @Override
    public synchronized RescueMission arriveAtShelter(String missionId, String actor) {
        RescueMission mission = requireMission(missionId);
        mission.arriveAtShelter(actor);
        return missionGateway.saveMission(mission);
    }

    @Override
    public synchronized RescueMission confirmCompletion(String missionId, String actor) {
        RescueMission mission = requireMission(missionId);
        mission.confirmCompletion(actor);
        RescueMission saved = missionGateway.saveMission(mission);

        // Release locked resources through ResourceGateway
        releasePlanResources(mission.getPlanId());

        // Check if fully evacuated across all missions for this request
        evaluateAndResolveRequestIfFullyEvacuated(mission.getRequestId(), actor, "Mission " + missionId + " completion");

        return saved;
    }

    @Override
    public synchronized RescueMission blockMission(String missionId, String reason, String actor) {
        RescueMission mission = requireMission(missionId);
        mission.block(reason, actor);
        return missionGateway.saveMission(mission);
    }

    @Override
    public synchronized RescueMission resumeMission(String missionId, String actor) {
        RescueMission mission = requireMission(missionId);
        mission.resume(actor);
        return missionGateway.saveMission(mission);
    }

    @Override
    public synchronized RescueMission cancelMission(String missionId, String reason, String actor) {
        RescueMission mission = requireMission(missionId);
        mission.cancel(reason, actor);
        RescueMission saved = missionGateway.saveMission(mission);

        // Release resources on cancellation
        releasePlanResources(mission.getPlanId());

        // Return request to QUEUED so it can be replanned
        requestGateway.transitionRequestStatus(
                mission.getRequestId(),
                RequestStatus.QUEUED,
                actor,
                "Mission cancelled (" + reason + "). Re-queued for planning."
        );

        return saved;
    }

    @Override
    public synchronized EvacuationRecord recordEvacuationTrip(String missionId, int tripNumber, int peoplePickedUp,
                                                             int peopleDelivered, String destinationShelterId,
                                                             int peopleRemaining, int peopleUnaccountedFor, String notes) {
        RescueMission mission = requireMission(missionId);

        // Verify destination shelter is open and has capacity (Requirement: don't allow delivery to closed/full shelter)
        if (destinationShelterId != null) {
            Optional<Shelter> shelterOpt = shelterGateway.getShelterById(destinationShelterId);
            if (shelterOpt.isPresent()) {
                Shelter s = shelterOpt.get();
                if (!s.isOpen()) {
                    throw new IllegalStateException("Cannot record evacuation trip: Destination shelter " + s.getName() + " is CLOSED or FULL.");
                }
                if (peopleDelivered > 0 && !s.canAccommodate(peopleDelivered)) {
                    throw new IllegalStateException("Cannot record evacuation trip: Destination shelter " + s.getName() + " has insufficient capacity (" + s.getRemainingCapacity() + " remaining).");
                }
            }
        }

        String recordId = "EVAC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        EvacuationOutcomeType outcome = (peopleRemaining > 0 || peopleUnaccountedFor > 0)
                ? EvacuationOutcomeType.PARTIAL_EVACUATION
                : EvacuationOutcomeType.FULL_EVACUATION;

        EvacuationRecord record = new EvacuationRecord(
                recordId,
                missionId,
                mission.getRequestId(),
                tripNumber,
                peoplePickedUp,
                peopleDelivered,
                peopleRemaining,
                peopleUnaccountedFor,
                destinationShelterId,
                outcome,
                notes,
                peopleRemaining > 0,
                LocalDateTime.now()
        );

        EvacuationRecord saved = evacuationRecordRepository.save(record);

        // Admit evacuees into destination shelter
        if (peopleDelivered > 0 && destinationShelterId != null) {
            shelterGateway.admitEvacuees(destinationShelterId, peopleDelivered);
        }

        // Evaluate request status and report evacuation progress upstream
        evaluateAndResolveRequestIfFullyEvacuated(mission.getRequestId(), "TACTICAL_DISPATCHER", "Trip #" + tripNumber + " delivery");

        return saved;
    }

    @Override
    public List<EvacuationRecord> getRecordsByMissionId(String missionId) {
        return evacuationRecordRepository.findByMissionId(missionId);
    }

    @Override
    public List<EvacuationRecord> getRecordsByRequestId(Long requestId) {
        return evacuationRecordRepository.findByRequestId(requestId);
    }

    private synchronized void evaluateAndResolveRequestIfFullyEvacuated(Long requestId, String actor, String triggerSource) {
        if (requestId == null) return;

        List<EvacuationRecord> allRecords = evacuationRecordRepository.findByRequestId(requestId);
        int totalDelivered = allRecords.stream()
                .mapToInt(EvacuationRecord::getPeopleDelivered)
                .sum();
        int latestRemaining = allRecords.isEmpty() ? 0 : allRecords.get(allRecords.size() - 1).getPeopleRemaining();

        int originalPeople = 0;
        Optional<EmergencyRequest> reqOpt = requestGateway.getRequestById(requestId);
        if (reqOpt.isPresent()) {
            EmergencyRequest req = reqOpt.get();
            originalPeople = req.getPeopleAffected();
            if (req instanceof RescueRequest rescue) {
                originalPeople = Math.max(originalPeople, rescue.getPeopleInImmediateDanger());
            }
        }
        if (originalPeople <= 0 && !allRecords.isEmpty()) {
            EvacuationRecord firstTrip = allRecords.get(0);
            originalPeople = firstTrip.getPeoplePickedUp() + firstTrip.getPeopleRemaining();
        }

        // If total delivered equals or exceeds original headcount, no individuals remain
        if (originalPeople > 0 && totalDelivered >= originalPeople) {
            latestRemaining = 0;
        }

        boolean fullyEvacuated = (originalPeople > 0 && totalDelivered >= originalPeople && latestRemaining == 0);

        if (fullyEvacuated) {
            log.info("Full evacuation verified ({}) for Request #{}: all {} individuals safely delivered to shelter. Marking RESOLVED.",
                    triggerSource, requestId, originalPeople);
            requestGateway.transitionRequestStatus(
                    requestId,
                    RequestStatus.RESOLVED,
                    actor != null ? actor : "RESCUE_MODULE",
                    String.format("All %d individuals safely evacuated to shelter across missions.", originalPeople)
            );
            requestGateway.reportEvacuationOutcome(
                    requestId,
                    totalDelivered,
                    0,
                    String.format("All %d evacuees safely delivered to shelter. Incident resolved.", originalPeople)
            );
        } else {
            log.info("Evacuation in progress ({}) for Request #{}: {} of {} delivered across missions ({} remaining). Request remains IN_PROGRESS.",
                    triggerSource, requestId, totalDelivered, originalPeople, latestRemaining);
            requestGateway.reportEvacuationOutcome(
                    requestId,
                    totalDelivered,
                    latestRemaining,
                    String.format("%s: %d delivered, %d remaining across missions. Evacuation in progress.",
                            triggerSource, totalDelivered, latestRemaining)
            );
        }
    }

    private RescueMission requireMission(String missionId) {
        return missionGateway.getMissionById(missionId)
                .orElseThrow(() -> new IllegalArgumentException("RescueMission not found: " + missionId));
    }

    private void releasePlanResources(String planId) {
        if (planId == null) return;
        planRepository.findById(planId).ifPresent(plan -> {
            resourceGateway.releaseResources(plan.getPlanId(), plan.getBoatId(), plan.getTeamId());
            if (plan.getDestinationShelterId() != null) {
                shelterGateway.releaseShelterCapacity(plan.getDestinationShelterId(), plan.getBoatCapacity());
            }
        });
    }
}


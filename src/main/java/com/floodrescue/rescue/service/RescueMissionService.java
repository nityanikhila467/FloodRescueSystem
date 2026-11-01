package com.floodrescue.rescue.service;

import com.floodrescue.rescue.domain.model.EvacuationRecord;
import com.floodrescue.rescue.domain.model.RescueMission;

import java.util.List;
import java.util.Optional;

/**
 * Service managing field mission execution milestones, evacuation outcome recording,
 * resource release, and upstream request lifecycle reporting.
 */
public interface RescueMissionService {

    Optional<RescueMission> getMissionById(String missionId);

    List<RescueMission> getMissionsByRequestId(Long requestId);

    List<RescueMission> getActiveMissions();

    RescueMission dispatchMission(String missionId, String actor);

    RescueMission arriveAtScene(String missionId, String actor);

    RescueMission startEvacuation(String missionId, String actor);

    RescueMission arriveAtShelter(String missionId, String actor);

    RescueMission confirmCompletion(String missionId, String actor);

    RescueMission blockMission(String missionId, String reason, String actor);

    RescueMission resumeMission(String missionId, String actor);

    RescueMission cancelMission(String missionId, String reason, String actor);

    EvacuationRecord recordEvacuationTrip(String missionId, int tripNumber, int peoplePickedUp,
                                         int peopleDelivered, String destinationShelterId,
                                         int peopleRemaining, int peopleUnaccountedFor, String notes);

    List<EvacuationRecord> getRecordsByMissionId(String missionId);

    List<EvacuationRecord> getRecordsByRequestId(Long requestId);
}


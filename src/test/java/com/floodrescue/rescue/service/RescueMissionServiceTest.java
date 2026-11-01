package com.floodrescue.rescue.service;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.rescue.domain.enums.MissionStage;
import com.floodrescue.rescue.domain.enums.MissionStatus;
import com.floodrescue.rescue.domain.enums.PlanStatus;
import com.floodrescue.rescue.domain.model.EvacuationRecord;
import com.floodrescue.rescue.domain.model.RescueMission;
import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.gateway.MissionGateway;
import com.floodrescue.rescue.gateway.RequestGateway;
import com.floodrescue.rescue.gateway.ResourceGateway;
import com.floodrescue.rescue.gateway.ShelterGateway;
import com.floodrescue.rescue.repository.EvacuationRecordRepository;
import com.floodrescue.rescue.repository.InMemoryEvacuationRecordRepository;
import com.floodrescue.rescue.repository.InMemoryRescueMissionRepository;
import com.floodrescue.rescue.repository.InMemoryRescuePlanRepository;
import com.floodrescue.rescue.repository.RescueMissionRepository;
import com.floodrescue.rescue.repository.RescuePlanRepository;
import com.floodrescue.rescue.service.impl.RescueMissionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@DisplayName("Phase 2 & 3: RescueMissionService Milestone & Partial Evacuation Tests")
class RescueMissionServiceTest {

    private RescueMissionRepository missionRepository;
    private RescuePlanRepository planRepository;
    private EvacuationRecordRepository recordRepository;
    private RequestGateway requestGateway;
    private ResourceGateway resourceGateway;
    private ShelterGateway shelterGateway;
    private MissionGateway missionGateway;

    private RescueMissionServiceImpl missionService;

    @BeforeEach
    void setUp() {
        missionRepository = new InMemoryRescueMissionRepository();
        planRepository = new InMemoryRescuePlanRepository();
        recordRepository = new InMemoryEvacuationRecordRepository();
        requestGateway = mock(RequestGateway.class);
        resourceGateway = mock(ResourceGateway.class);
        shelterGateway = mock(ShelterGateway.class);

        missionGateway = mock(MissionGateway.class);
        when(missionGateway.getMissionById(anyString())).thenAnswer(i -> missionRepository.findById(i.getArgument(0)));
        when(missionGateway.saveMission(any(RescueMission.class))).thenAnswer(i -> missionRepository.save(i.getArgument(0)));

        missionService = new RescueMissionServiceImpl(
                missionGateway, planRepository, requestGateway,
                resourceGateway, shelterGateway, recordRepository
        );
    }

    private RescuePlan createAndSaveApprovedPlan(String planId, Long requestId) {
        RescuePlan plan = new RescuePlan(
                planId, requestId, 1L,
                "BOAT-01", "Zodiac", 10,
                "TEAM-01", "Alpha", Collections.emptyList(),
                "SHELTER-1", "Civic Arena",
                null, null, 15.0, true,
                Collections.emptyList(), null, "Recommended", "", PlanStatus.FEASIBLE
        );
        plan.approve("DISPATCHER");
        planRepository.save(plan);
        return plan;
    }

    @Test
    @DisplayName("Dispatching mission transitions Person 1 request to ASSIGNED")
    void testDispatchMissionTransitionsRequest() {
        createAndSaveApprovedPlan("PLAN-01", 10L);
        RescueMission mission = new RescueMission("MSN-01", "PLAN-01", 10L, "CORR-10");
        missionRepository.save(mission);

        RescueMission dispatched = missionService.dispatchMission("MSN-01", "COMMANDER_X");

        assertEquals(MissionStatus.DISPATCHED, dispatched.getStatus());
        assertEquals(MissionStage.DISPATCHED, dispatched.getCurrentStage());

        verify(requestGateway).transitionRequestStatus(
                eq(10L), eq(RequestStatus.ASSIGNED), eq("COMMANDER_X"), anyString()
        );
    }

    @Test
    @DisplayName("Arriving on scene transitions Person 1 request to IN_PROGRESS")
    void testArriveOnSceneTransitionsRequest() {
        createAndSaveApprovedPlan("PLAN-02", 20L);
        RescueMission mission = new RescueMission("MSN-02", "PLAN-02", 20L, "CORR-20");
        missionRepository.save(mission);

        missionService.dispatchMission("MSN-02", "COMMANDER_X");
        RescueMission onScene = missionService.arriveAtScene("MSN-02", "TEAM_LEAD");

        assertEquals(MissionStatus.IN_PROGRESS, onScene.getStatus());
        assertEquals(MissionStage.ARRIVED_AT_SCENE, onScene.getCurrentStage());

        verify(requestGateway).transitionRequestStatus(
                eq(20L), eq(RequestStatus.IN_PROGRESS), eq("TEAM_LEAD"), anyString()
        );
    }

    @Test
    @DisplayName("Partial evacuation (24 delivered, 4 remaining) keeps request IN_PROGRESS, not RESOLVED")
    void testPartialEvacuationDoesNotResolveRequest() {
        createAndSaveApprovedPlan("PLAN-03", 30L);
        RescueMission mission = new RescueMission("MSN-03", "PLAN-03", 30L, "CORR-30");
        missionRepository.save(mission);

        missionService.dispatchMission("MSN-03", "CMD");
        missionService.arriveAtScene("MSN-03", "TEAM");
        missionService.startEvacuation("MSN-03", "TEAM");

        // Record wave 1 delivery: 24 delivered, 4 remaining
        EvacuationRecord record = missionService.recordEvacuationTrip(
                "MSN-03", 1, 24, 24, "SHELTER-1", 4, 0, "Wave 1 complete, 4 on roof"
        );

        assertFalse(record.isCompletelyResolved());
        assertEquals(4, record.getPeopleRemaining());
        verify(shelterGateway).admitEvacuees("SHELTER-1", 24);

        // Confirm mission completion
        missionService.arriveAtShelter("MSN-03", "TEAM");
        RescueMission completed = missionService.confirmCompletion("MSN-03", "CMD");

        assertEquals(MissionStatus.COMPLETED, completed.getStatus());

        // Verifies resources are released
        verify(resourceGateway).releaseResources(eq("PLAN-03"), eq("BOAT-01"), eq("TEAM-01"));

        // Verifies request status is NOT set to RESOLVED
        verify(requestGateway, never()).transitionRequestStatus(eq(30L), eq(RequestStatus.RESOLVED), anyString(), anyString());

        // Verifies partial outcome progress reported (both per-trip and final mission outcome)
        verify(requestGateway, times(2)).reportEvacuationOutcome(eq(30L), eq(24), eq(4), anyString());
    }

    @Test
    @DisplayName("Two-mission full evacuation (24 delivered in MSN-1, 4 delivered in MSN-2) moves request to RESOLVED")
    void testTwoMissionsFullEvacuationResolvesRequest() {
        // Setup original request of 28 people
        EmergencyRequest mockReq = mock(EmergencyRequest.class);
        when(mockReq.getPeopleAffected()).thenReturn(28);
        when(requestGateway.getRequestById(40L)).thenReturn(Optional.of(mockReq));

        // Mission 1: Delivers 24 of 28, leaving 4
        createAndSaveApprovedPlan("PLAN-04A", 40L);
        RescueMission mission1 = new RescueMission("MSN-04A", "PLAN-04A", 40L, "CORR-40");
        missionRepository.save(mission1);

        missionService.dispatchMission("MSN-04A", "CMD1");
        missionService.arriveAtScene("MSN-04A", "TEAM1");
        missionService.startEvacuation("MSN-04A", "TEAM1");
        missionService.recordEvacuationTrip("MSN-04A", 1, 24, 24, "SHELTER-1", 4, 0, "Mission 1 wave 1");
        missionService.arriveAtShelter("MSN-04A", "TEAM1");
        missionService.confirmCompletion("MSN-04A", "CMD1");

        // Request must NOT be resolved yet
        verify(requestGateway, never()).transitionRequestStatus(eq(40L), eq(RequestStatus.RESOLVED), anyString(), anyString());

        // Mission 2: Delivers remaining 4 of 28, leaving 0
        createAndSaveApprovedPlan("PLAN-04B", 40L);
        RescueMission mission2 = new RescueMission("MSN-04B", "PLAN-04B", 40L, "CORR-40");
        missionRepository.save(mission2);

        missionService.dispatchMission("MSN-04B", "CMD2");
        missionService.arriveAtScene("MSN-04B", "TEAM2");
        missionService.startEvacuation("MSN-04B", "TEAM2");
        missionService.recordEvacuationTrip("MSN-04B", 1, 4, 4, "SHELTER-1", 0, 0, "Mission 2 final wave");
        missionService.arriveAtShelter("MSN-04B", "TEAM2");

        // Confirm completion of Mission 2
        RescueMission completed2 = missionService.confirmCompletion("MSN-04B", "CMD2");

        assertEquals(MissionStatus.COMPLETED, completed2.getStatus());

        // Request MUST now transition to RESOLVED!
        verify(requestGateway, atLeastOnce()).transitionRequestStatus(
                eq(40L),
                eq(RequestStatus.RESOLVED),
                anyString(),
                contains("All 28 individuals safely evacuated")
        );

        // Verified full outcome progress reported
        verify(requestGateway, atLeastOnce()).reportEvacuationOutcome(
                eq(40L),
                eq(28),
                eq(0),
                contains("All 28 evacuees safely delivered")
        );
    }

    @Test
    @DisplayName("Recording a trip that leaves 0 remaining and completes headcount resolves request immediately")
    void testRecordingTripLeavingZeroRemainingResolvesRequestImmediately() {
        EmergencyRequest mockReq = mock(EmergencyRequest.class);
        when(mockReq.getPeopleAffected()).thenReturn(10);
        when(requestGateway.getRequestById(50L)).thenReturn(Optional.of(mockReq));

        createAndSaveApprovedPlan("PLAN-05", 50L);
        RescueMission mission = new RescueMission("MSN-05", "PLAN-05", 50L, "CORR-50");
        missionRepository.save(mission);

        missionService.dispatchMission("MSN-05", "CMD");
        missionService.arriveAtScene("MSN-05", "TEAM");
        missionService.startEvacuation("MSN-05", "TEAM");

        // Record single trip with 10 delivered and 0 remaining
        missionService.recordEvacuationTrip("MSN-05", 1, 10, 10, "SHELTER-1", 0, 0, "All 10 rescued");

        // Must immediately transition to RESOLVED without waiting for mission completion
        verify(requestGateway).transitionRequestStatus(
                eq(50L),
                eq(RequestStatus.RESOLVED),
                anyString(),
                contains("All 10 individuals safely evacuated")
        );
    }
}

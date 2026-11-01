package com.floodrescue.rescue.service;

import com.floodrescue.model.RescueRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.rescue.domain.enums.PlanStatus;
import com.floodrescue.rescue.domain.model.RescueAssessment;
import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.domain.model.Shelter;
import com.floodrescue.rescue.gateway.MissionGateway;
import com.floodrescue.rescue.gateway.RequestGateway;
import com.floodrescue.rescue.gateway.ResourceGateway;
import com.floodrescue.rescue.gateway.ShelterGateway;
import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;
import com.floodrescue.rescue.optimization.OptimizationResult;
import com.floodrescue.rescue.optimization.RescuePlanOptimizer;
import com.floodrescue.rescue.optimization.RoutePlanner;
import com.floodrescue.rescue.repository.InMemoryRescuePlanRepository;
import com.floodrescue.rescue.repository.RescuePlanRepository;
import com.floodrescue.rescue.service.impl.RescuePlanningServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@DisplayName("Phase 4: RescuePlanningService Plan Generation, Approval & Reservation Tests")
class RescuePlanningServiceTest {

    private RescueAssessmentService assessmentService;
    private RescuePlanOptimizer planOptimizer;
    private RoutePlanner routePlanner;
    private RescuePlanRepository planRepository;
    private RequestGateway requestGateway;
    private ResourceGateway resourceGateway;
    private ShelterGateway shelterGateway;
    private MissionGateway missionGateway;

    private RescuePlanningServiceImpl planningService;

    @BeforeEach
    void setUp() {
        assessmentService = mock(RescueAssessmentService.class);
        planOptimizer = mock(RescuePlanOptimizer.class);
        routePlanner = mock(RoutePlanner.class);
        planRepository = new InMemoryRescuePlanRepository();
        requestGateway = mock(RequestGateway.class);
        resourceGateway = mock(ResourceGateway.class);
        shelterGateway = mock(ShelterGateway.class);
        missionGateway = mock(MissionGateway.class);

        planningService = new RescuePlanningServiceImpl(
                assessmentService, planOptimizer, routePlanner,
                planRepository, requestGateway, resourceGateway,
                shelterGateway, missionGateway
        );
    }

    @Test
    @DisplayName("generatePlansForRequest retrieves resources, invokes optimizer, and saves candidates in repository")
    void testGeneratePlansForRequest() {
        RescueRequest req = new RescueRequest();
        req.setRequestId(10L);
        req.setSeverity(Severity.HIGH);
        req.setStatus(RequestStatus.QUEUED);
        req.setZone(new Zone("Zone A", "HIGH", 10000, 2.5));

        RescueAssessment assessment = mock(RescueAssessment.class);
        when(assessment.getRequestId()).thenReturn(10L);

        when(requestGateway.getRequestById(10L)).thenReturn(Optional.of(req));
        when(assessmentService.getLatestAssessment(10L)).thenReturn(Optional.of(assessment));

        BoatResource boat = new BoatResource("BOAT-01", "Zodiac", "IRB", 8, 20.0, 0.3, true, List.of("LIFE_JACKETS"), true);
        RescueTeamResource team = new RescueTeamResource("TEAM-01", "Alpha", 4, List.of("SWIFT_WATER_RESCUE"), "Zone A", true);
        Shelter shelter = new Shelter("SHELTER-1", "Arena", 1, "Address", 100, 10, 0, true, true);

        when(resourceGateway.getAvailableBoats()).thenReturn(List.of(boat));
        when(resourceGateway.getAvailableTeams()).thenReturn(List.of(team));
        when(shelterGateway.getAllShelters()).thenReturn(List.of(shelter));

        RescuePlan plan1 = new RescuePlan(
                "PLAN-01", 10L, 1L, "BOAT-01", "Zodiac", 8,
                "TEAM-01", "Alpha", List.of(), "SHELTER-1", "Arena",
                null, null, 15.0, true, List.of(), null, "Recommended", "", PlanStatus.FEASIBLE
        );
        RescuePlan plan2 = new RescuePlan(
                "PLAN-02", 10L, 1L, "BOAT-02", "Calm", 8,
                "TEAM-01", "Alpha", List.of(), "SHELTER-1", "Arena",
                null, null, 25.0, false, List.of(), null, "", "Unsuitable draft", PlanStatus.REJECTED
        );

        OptimizationResult optResult = new OptimizationResult(10L, plan1, List.of(plan1), List.of(plan2), null);
        when(planOptimizer.optimize(any(), any(), any(), any(), any(), any(), any())).thenReturn(optResult);

        OptimizationResult result = planningService.generatePlansForRequest(10L);

        assertTrue(result.isFeasible());
        assertEquals("PLAN-01", result.getRecommendedPlan().get().getPlanId());

        // Verifies both feasible and rejected plans were persisted in the repository
        assertEquals(2, planRepository.findByRequestId(10L).size());
        assertTrue(planRepository.findById("PLAN-01").isPresent());
        assertTrue(planRepository.findById("PLAN-02").isPresent());
    }

    @Test
    @DisplayName("Two-phase reservation locks resources at approval and transitions request status")
    void testApprovePlanLocksResourcesAndTransitionsStatus() {
        RescuePlan plan = new RescuePlan(
                "PLAN-10", 10L, 1L, "BOAT-01", "Zodiac", 8,
                "TEAM-01", "Alpha", List.of(), "SHELTER-1", "Arena",
                null, null, 15.0, true, List.of(), null, "Recommended", "", PlanStatus.FEASIBLE
        );
        planRepository.save(plan);

        when(resourceGateway.reserveResources("PLAN-10", "BOAT-01", "TEAM-01")).thenReturn(true);
        when(shelterGateway.reserveShelterCapacity("SHELTER-1", 8)).thenReturn(true);

        RescuePlan approved = planningService.approvePlan("PLAN-10", "INCIDENT_COMMANDER");

        assertEquals(PlanStatus.APPROVED, approved.getStatus());
        assertEquals("INCIDENT_COMMANDER", approved.getApprovedBy());

        // Verifies two-phase reservation calls
        verify(resourceGateway).reserveResources("PLAN-10", "BOAT-01", "TEAM-01");
        verify(shelterGateway).reserveShelterCapacity("SHELTER-1", 8);

        // Verifies mission was spawned
        verify(missionGateway).createMission(approved);

        // Verifies request status transitioned to ASSIGNED
        verify(requestGateway).transitionRequestStatus(
                eq(10L), eq(RequestStatus.ASSIGNED), eq("INCIDENT_COMMANDER"), anyString()
        );
    }

    @Test
    @DisplayName("Reservation conflict at approval time marks plan EXPIRED and aborts approval")
    void testReservationConflictExpiresPlan() {
        RescuePlan plan = new RescuePlan(
                "PLAN-11", 11L, 1L, "BOAT-01", "Zodiac", 8,
                "TEAM-01", "Alpha", List.of(), "SHELTER-1", "Arena",
                null, null, 15.0, true, List.of(), null, "Recommended", "", PlanStatus.FEASIBLE
        );
        planRepository.save(plan);

        // Another operator already booked the boat
        when(resourceGateway.reserveResources("PLAN-11", "BOAT-01", "TEAM-01")).thenReturn(false);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                planningService.approvePlan("PLAN-11", "OPERATOR_2")
        );

        assertTrue(ex.getMessage().contains("reservation failed"));
        assertEquals(PlanStatus.EXPIRED, plan.getStatus(), "Plan must be marked EXPIRED on reservation conflict");

        // Verifies no mission was created and request was not assigned
        verifyNoInteractions(missionGateway);
        verify(requestGateway, never()).transitionRequestStatus(anyLong(), any(), anyString(), anyString());
    }
}

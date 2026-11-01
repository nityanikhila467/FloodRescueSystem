package com.floodrescue.rescue.service;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.RescueRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.AccessDifficulty;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.rescue.domain.enums.MissionStatus;
import com.floodrescue.rescue.domain.enums.PlanStatus;
import com.floodrescue.rescue.domain.model.RescueMission;
import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.domain.model.Shelter;
import com.floodrescue.rescue.dto.DynamicReplanningResultDTO;
import com.floodrescue.rescue.gateway.ShelterGateway;
import com.floodrescue.rescue.gateway.dto.ReplanningEvent;
import com.floodrescue.rescue.optimization.OptimizationResult;
import com.floodrescue.rescue.repository.RescuePlanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DisplayName("Phase 5: Dynamic Replanning & Automated Condition Change Adaptation Tests")
class DynamicReplanningServiceTest {

    @Autowired
    private DynamicReplanningService dynamicReplanningService;

    @Autowired
    private RescuePlanningService rescuePlanningService;

    @Autowired
    private RescueMissionService rescueMissionService;

    @Autowired
    private RescuePlanRepository rescuePlanRepository;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private HistoryRepository historyRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    @Autowired
    private ShelterGateway shelterGateway;

    private Zone zoneA;

    @BeforeEach
    void setUp() {
        dynamicReplanningService.resetDynamicConditions();

        zoneA = zoneRepository.findAll().stream()
                .filter(z -> "Zone A".equalsIgnoreCase(z.getZoneName()))
                .findFirst()
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 5000, 2.5)));
    }

    @Test
    @DisplayName("Scenario 1: Route blocked on an unapproved candidate plan triggers plan expiry and audit trail")
    void testRouteBlockedOnUnapprovedPlan() {
        // 1. Create a rescue request in Zone A (Zone ID 1)
        RescueRequest req = new RescueRequest(12, AccessDifficulty.EASY, "Field staging extraction point");
        req.setZone(zoneA);
        req.setSeverity(Severity.MEDIUM);
        EmergencyRequest savedReq = emergencyRequestRepository.save(req);

        // 2. Generate candidate rescue plans (which use route edge Z1-SH1 to Shelter 1)
        OptimizationResult optResult = rescuePlanningService.generatePlansForRequest(savedReq.getRequestId());
        assertTrue(optResult.isFeasible(), "Candidate plans should be feasible");
        RescuePlan unapprovedPlan = optResult.getRecommendedPlan().orElseThrow();
        assertEquals(PlanStatus.FEASIBLE, unapprovedPlan.getStatus());
        assertFalse(unapprovedPlan.isApproved());

        // 3. Dispatch dynamic event: ROUTE_BLOCKED on edge Z1-SH1
        String eventId = "EVT-ROUTE-BLOCKED-" + UUID.randomUUID();
        ReplanningEvent event = new ReplanningEvent(
                eventId,
                ReplanningEvent.EventType.ROUTE_BLOCKED,
                "[DEMO DATA] FIELD_SENSORS",
                savedReq.getRequestId(),
                null,
                unapprovedPlan.getPlanId(),
                null,
                "Z1-SH1",
                "Submerged tree debris blocking channel Z1-SH1",
                LocalDateTime.now()
        );

        DynamicReplanningResultDTO result = dynamicReplanningService.processConditionChange(event);

        // 4. Verify unapproved plan is marked EXPIRED
        assertTrue(result.isProcessed());
        assertFalse(result.isDuplicate());
        assertTrue(result.getExpiredPlanIds().contains(unapprovedPlan.getPlanId()),
                "Unapproved plan should be included in expired plan IDs list");

        RescuePlan updatedPlan = rescuePlanRepository.findById(unapprovedPlan.getPlanId()).orElseThrow();
        assertEquals(PlanStatus.EXPIRED, updatedPlan.getStatus(), "Unapproved plan status should be EXPIRED");

        // 5. Verify PLAN_EXPIRED event written to Person 1's history repository
        List<RequestEvent> history = historyRepository.findByRequestIdOrderByEventTimestampAsc(savedReq.getRequestId());
        boolean hasExpiredAudit = history.stream()
                .anyMatch(h -> "PLAN_EXPIRED".equalsIgnoreCase(h.getAction()));
        assertTrue(hasExpiredAudit, "Audit trail must record PLAN_EXPIRED in RequestEvent history");
    }

    @Test
    @DisplayName("Scenario 2: Shelter full on active mission blocks mission, generates revised proposal, releases old resources on approval")
    void testShelterFullOnActiveMissionAndApproval() {
        // 1. Create and approve a mission with destination SHELTER-1
        RescueRequest req = new RescueRequest(15, AccessDifficulty.DIFFICULT, "Rapid rising waters near marina");
        req.setZone(zoneA);
        req.setSeverity(Severity.HIGH);
        EmergencyRequest savedReq = emergencyRequestRepository.save(req);

        OptimizationResult optResult = rescuePlanningService.generatePlansForRequest(savedReq.getRequestId());
        assertTrue(optResult.isFeasible());
        RescuePlan originalPlan = optResult.getRecommendedPlan().orElseThrow();

        RescuePlan approvedOriginal = rescuePlanningService.approvePlan(originalPlan.getPlanId(), "TACTICAL_COMMANDER");
        assertEquals(PlanStatus.APPROVED, approvedOriginal.getStatus());

        // Locate created mission
        List<RescueMission> activeMissions = rescueMissionService.getActiveMissions();
        RescueMission mission = activeMissions.stream()
                .filter(m -> m.getRequestId().equals(savedReq.getRequestId()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Active mission not found"));

        // Dispatch mission into field
        rescueMissionService.dispatchMission(mission.getMissionId(), "DISPATCHER");

        // 2. Simulate condition: SHELTER_CLOSED_OR_FULL on destination shelter
        String destShelterId = approvedOriginal.getDestinationShelterId();
        String eventId = "EVT-SHELTER-FULL-" + UUID.randomUUID();
        ReplanningEvent shelterEvent = new ReplanningEvent(
                eventId,
                ReplanningEvent.EventType.SHELTER_CLOSED_OR_FULL,
                "[DEMO DATA] SHELTER_LOGISTICS",
                savedReq.getRequestId(),
                mission.getMissionId(),
                approvedOriginal.getPlanId(),
                destShelterId,
                null,
                "Shelter " + destShelterId + " reached critical overcrowding capacity",
                LocalDateTime.now()
        );

        DynamicReplanningResultDTO result = dynamicReplanningService.processConditionChange(shelterEvent);

        // 3. Verify mission is marked BLOCKED (never silently modified)
        assertTrue(result.isProcessed());
        assertTrue(result.getBlockedMissionIds().contains(mission.getMissionId()),
                "Active mission should be recorded in blocked mission list");

        RescueMission blockedMission = rescueMissionService.getMissionById(mission.getMissionId()).orElseThrow();
        assertEquals(MissionStatus.BLOCKED, blockedMission.getStatus(), "Mission status must transition to BLOCKED");

        // Verify MISSION_BLOCKED event recorded in audit trail
        List<RequestEvent> history = historyRepository.findByRequestIdOrderByEventTimestampAsc(savedReq.getRequestId());
        boolean hasBlockedAudit = history.stream()
                .anyMatch(h -> "MISSION_BLOCKED".equalsIgnoreCase(h.getAction()));
        assertTrue(hasBlockedAudit, "Audit trail must record MISSION_BLOCKED event");

        // 4. Verify revised plan proposal is generated with an alternative shelter
        assertNotNull(result.getRevisedPlan(), "Revised plan proposal must be generated");
        assertEquals(approvedOriginal.getPlanId(), result.getRevisedPlan().getSupersedesPlanId(),
                "Revised plan must reference superseded plan ID");
        assertNotEquals(destShelterId, result.getRevisedPlan().getDestinationShelterId(),
                "Revised plan must select an alternative available destination shelter");

        // Mission must remain BLOCKED until explicit operator approval
        RescueMission stillBlocked = rescueMissionService.getMissionById(mission.getMissionId()).orElseThrow();
        assertEquals(MissionStatus.BLOCKED, stillBlocked.getStatus());

        // 5. Operator explicitly clicks Approve Revised Plan
        RescuePlan approvedRevised = dynamicReplanningService.approveRevisedPlan(result.getRevisedPlan().getPlanId(), "TACTICAL_COMMANDER");
        assertEquals(PlanStatus.APPROVED, approvedRevised.getStatus());

        // Verify mission resumed and updated
        RescueMission resumedMission = rescueMissionService.getMissionById(mission.getMissionId()).orElseThrow();
        assertEquals(MissionStatus.IN_PROGRESS, resumedMission.getStatus(), "Resumed mission status must be IN_PROGRESS");
        assertEquals(approvedRevised.getPlanId(), resumedMission.getPlanId(), "Mission must be updated to new plan");

        // Verify old plan was expired and superseded
        RescuePlan oldPlanCheck = rescuePlanRepository.findById(approvedOriginal.getPlanId()).orElseThrow();
        assertEquals(PlanStatus.EXPIRED, oldPlanCheck.getStatus(), "Superseded plan must be EXPIRED");

        // Verify REVISED_PLAN_APPROVED logged in history
        List<RequestEvent> updatedHistory = historyRepository.findByRequestIdOrderByEventTimestampAsc(savedReq.getRequestId());
        boolean hasApprovedAudit = updatedHistory.stream()
                .anyMatch(h -> "REVISED_PLAN_APPROVED".equalsIgnoreCase(h.getAction()));
        assertTrue(hasApprovedAudit, "Audit trail must record REVISED_PLAN_APPROVED event");
    }

    @Test
    @DisplayName("Scenario 3: Duplicate event is detected and ignored without duplicate side effects")
    void testDuplicateEventSuppression() {
        String fixedEventId = "EVT-IDEMPOTENT-TEST-42";
        ReplanningEvent firstEvent = new ReplanningEvent(
                fixedEventId,
                ReplanningEvent.EventType.ROUTE_BLOCKED,
                "[DEMO DATA] FIELD_SENSORS",
                null,
                null,
                null,
                null,
                "Z2-SH2",
                "Tree obstruction on Z2-SH2",
                LocalDateTime.now()
        );

        // First occurrence: should be processed
        DynamicReplanningResultDTO result1 = dynamicReplanningService.processConditionChange(firstEvent);
        assertTrue(result1.isProcessed(), "First occurrence should be processed");
        assertFalse(result1.isDuplicate(), "First occurrence is not duplicate");

        // Second occurrence with identical eventId: must be detected as duplicate
        ReplanningEvent duplicateEvent = new ReplanningEvent(
                fixedEventId,
                ReplanningEvent.EventType.ROUTE_BLOCKED,
                "[DEMO DATA] FIELD_SENSORS",
                null,
                null,
                null,
                null,
                "Z2-SH2",
                "Duplicate alert retry",
                LocalDateTime.now()
        );

        DynamicReplanningResultDTO result2 = dynamicReplanningService.processConditionChange(duplicateEvent);
        assertFalse(result2.isProcessed(), "Duplicate event should not be re-processed");
        assertTrue(result2.isDuplicate(), "Duplicate flag must be true");
        assertEquals("Duplicate condition event detected; skipped re-processing.", result2.getMessage());
    }

    @Test
    @DisplayName("Scenario 4: No feasible alternative plan produces explicit explanation when all options fail")
    void testNoFeasibleAlternativePlan() {
        // 1. Create request
        RescueRequest req = new RescueRequest(20, AccessDifficulty.DIFFICULT, "Trapped evacuees");
        req.setZone(zoneA);
        req.setSeverity(Severity.HIGH);
        EmergencyRequest savedReq = emergencyRequestRepository.save(req);

        // 2. Simulate catastrophic conditions: close all destination shelters
        for (Shelter s : shelterGateway.getAllShelters()) {
            s.setOpen(false);
        }

        // 3. Trigger condition change
        ReplanningEvent event = new ReplanningEvent(
                "EVT-ALL-CLOSED-" + UUID.randomUUID(),
                ReplanningEvent.EventType.SHELTER_CLOSED_OR_FULL,
                "[DEMO DATA] EMERGENCY_MGMT",
                savedReq.getRequestId(),
                null,
                null,
                "SHELTER-1",
                null,
                "Regional shelter closure order",
                LocalDateTime.now()
        );

        DynamicReplanningResultDTO result = dynamicReplanningService.processConditionChange(event);

        // 4. Verify explicit no feasible plan result
        assertTrue(result.isProcessed());
        assertTrue(result.isNoFeasiblePlan(), "Result must explicitly indicate no feasible plan");
        assertNull(result.getRevisedPlan(), "No revised plan should be generated");
        assertNotNull(result.getNoFeasibleReason(), "Constraint failure explanation must be provided");
        assertTrue(result.getNoFeasibleReason().toLowerCase().contains("no feasible")
                || result.getNoFeasibleReason().toLowerCase().contains("failed")
                || result.getNoFeasibleReason().toLowerCase().contains("shelter"),
                "Explanation should articulate constraint reason");
    }
}

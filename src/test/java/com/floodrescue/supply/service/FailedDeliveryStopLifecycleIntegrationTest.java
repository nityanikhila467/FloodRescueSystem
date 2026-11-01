package com.floodrescue.supply.service;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.priority.PriorityManager;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.DeliveryStatus;
import com.floodrescue.supply.domain.enums.DeliveryStopStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.domain.model.DeliveryAuditLog;
import com.floodrescue.supply.domain.model.DeliveryMission;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryRecord;
import com.floodrescue.supply.domain.model.DeliveryStop;
import com.floodrescue.supply.domain.model.DeliveryStopAllocation;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.domain.model.PlanDepotAllocation;
import com.floodrescue.supply.dto.CreateDeliveryPlanRequestDTO;
import com.floodrescue.supply.dto.DeliveryAuditLogResponseDTO;
import com.floodrescue.supply.dto.DeliveryMissionResponseDTO;
import com.floodrescue.supply.dto.DeliveryPlanResponseDTO;
import com.floodrescue.supply.dto.DeliveryStopResponseDTO;
import com.floodrescue.supply.dto.EligibleSupplyRequestDTO;
import com.floodrescue.supply.dto.RecordDeliveryRequestDTO;
import com.floodrescue.supply.repository.DeliveryAuditLogRepository;
import com.floodrescue.supply.repository.DeliveryMissionRepository;
import com.floodrescue.supply.repository.DeliveryPlanRepository;
import com.floodrescue.supply.repository.DeliveryRecordRepository;
import com.floodrescue.supply.repository.DeliveryStopAllocationRepository;
import com.floodrescue.supply.repository.DeliveryStopRepository;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import com.floodrescue.supply.repository.DepotInventoryRepository;
import com.floodrescue.supply.repository.DepotRepository;
import com.floodrescue.supply.repository.PlanDepotAllocationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Authoritative integration tests verifying the full lifecycle of a failed delivery stop:
 * Request queue synchronization, eligible demands reappearance, multi-depot stock release,
 * and immutable delivery audit consistency across all 12 mandatory operational scenarios.
 */
@SpringBootTest
@Transactional
public class FailedDeliveryStopLifecycleIntegrationTest {

    @Autowired
    private DeliveryPlanningService deliveryPlanningService;

    @Autowired
    private DeliveryExecutionService deliveryExecutionService;

    @Autowired
    private VehicleAssignmentService vehicleAssignmentService;

    @Autowired
    private DepotInventoryService depotInventoryService;

    @Autowired
    private SupplyRequestIntakeService supplyRequestIntakeService;

    @Autowired
    private DeliveryMissionRepository deliveryMissionRepository;

    @Autowired
    private DeliveryPlanRepository deliveryPlanRepository;

    @Autowired
    private DeliveryStopRepository deliveryStopRepository;

    @Autowired
    private DeliveryStopAllocationRepository deliveryStopAllocationRepository;

    @Autowired
    private PlanDepotAllocationRepository planDepotAllocationRepository;

    @Autowired
    private DeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private DeliveryVehicleRepository deliveryVehicleRepository;

    @Autowired
    private DeliveryAuditLogRepository deliveryAuditLogRepository;

    @Autowired
    private DepotRepository depotRepository;

    @Autowired
    private DepotInventoryRepository depotInventoryRepository;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private HistoryRepository historyRepository;

    @Autowired
    private PriorityManager priorityManager;

    @Autowired
    private ZoneRepository zoneRepository;

    @Autowired
    private RoadNetworkService roadNetworkService;

    private Zone zoneA;
    private Zone zoneB;
    private Depot depotAlpha;
    private Depot depotBeta;
    private DeliveryVehicle truck1;
    private DeliveryVehicle truck2;

    @BeforeEach
    void setUp() {
        roadNetworkService.resetRoadNetwork();

        zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12000, 2.5)));
        zoneB = zoneRepository.findByZoneName("Zone B")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone B", "MEDIUM", 8000, 1.5)));

        depotAlpha = new Depot("FailTest Depot Alpha", "101 Riverbank", zoneA, true);
        depotAlpha = depotRepository.save(depotAlpha);

        depotBeta = new Depot("FailTest Depot Beta", "202 Harbor", zoneB, true);
        depotBeta = depotRepository.save(depotBeta);

        truck1 = new DeliveryVehicle("FAIL-TRK-01", VehicleType.MEDIUM_TRUCK, 5000.0, 20.0, true, true, "Fail Truck 1");
        truck1 = deliveryVehicleRepository.save(truck1);

        truck2 = new DeliveryVehicle("FAIL-TRK-02", VehicleType.MEDIUM_TRUCK, 5000.0, 20.0, true, true, "Fail Truck 2");
        truck2 = deliveryVehicleRepository.save(truck2);
    }

    @AfterEach
    void tearDown() {
        roadNetworkService.resetRoadNetwork();
    }

    private FoodRequest createFoodRequest(Zone zone, int packets, Severity severity) {
        FoodRequest req = new FoodRequest(packets, 6, "Standard Emergency Food");
        req.setZone(zone);
        req.setStatus(RequestStatus.QUEUED);
        req.setSeverity(severity != null ? severity : Severity.HIGH);
        req.setCorrelationId("FAIL_STOP_TEST");
        FoodRequest saved = emergencyRequestRepository.save(req);
        priorityManager.enqueue(saved);
        return saved;
    }

    @Test
    @DisplayName("Scenario 1: Fully allocated request whose delivery stop fails returns to QUEUED and releases stock")
    void testScenario1_FullyAllocatedRequestStopFailsReturnsToQueuedAndReleasesStock() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Scenario 1 Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_1");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck1.getVehicleId(), "OFFICER_1");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_1", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);

        // Verify stock is reserved
        DepotInventory invBefore = depotInventoryService.getInventory(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(100.0, invBefore.getReservedQuantity());
        assertEquals(0.0, invBefore.getAvailableQuantity());

        // Mark stop FAILED
        DeliveryStopResponseDTO failedStop = deliveryExecutionService.markStopFailed(
                mission.getMissionId(), stop.getStopId(), "Bridge collapsed due to surging water", "OFFICER_1");

        assertEquals(DeliveryStopStatus.FAILED, failedStop.getStatus());

        // 1. Stock reservation is released
        DepotInventory invAfter = depotInventoryService.getInventory(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(0.0, invAfter.getReservedQuantity(), "Reserved quantity must be 0 after failure");
        assertEquals(100.0, invAfter.getAvailableQuantity(), "Available quantity must be restored to 100");

        // 2. Request returned to QUEUED
        EmergencyRequest reqInDb = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, reqInDb.getStatus());

        // 3. PriorityManager contains the request
        assertTrue(priorityManager.getQueuedRequests().stream().anyMatch(r -> r.getRequestId().equals(req.getRequestId())));
    }

    @Test
    @DisplayName("Scenario 2: Partially delivered request whose remaining delivery stop fails calculates outstanding quantity")
    void testScenario2_PartiallyDeliveredRequestRemainingStopFailsCalculatesOutstanding() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Scenario 2 Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_2");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck1.getVehicleId(), "OFFICER_2");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_2", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);

        deliveryExecutionService.markStopArrived(mission.getMissionId(), stop.getStopId(), "OPERATOR_2");

        // Deliver partial: 40 units out of 100
        deliveryExecutionService.recordDelivery(
                mission.getMissionId(),
                stop.getStopId(),
                new RecordDeliveryRequestDTO(req.getRequestId(), SupplyItemType.FOOD_RATIONS, 40.0, "OPERATOR_2", "Partial drop")
        );

        // Fail remaining 60 units at this stop
        DeliveryStopResponseDTO failedStop = deliveryExecutionService.markStopFailed(
                mission.getMissionId(), stop.getStopId(), "Hostile conditions after partial drop", "OFFICER_2");

        assertEquals(DeliveryStopStatus.FAILED, failedStop.getStatus());

        // Unfulfilled portion (60) released; deducted portion (40) is not released
        DepotInventory inv = depotInventoryService.getInventory(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(0.0, inv.getReservedQuantity());
        assertEquals(60.0, inv.getAvailableQuantity());

        // Canonical request returns to QUEUED with 60 remaining demand
        EmergencyRequest reqInDb = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, reqInDb.getStatus());
        assertEquals(60.0, supplyRequestIntakeService.getRemainingDemand(req.getRequestId()));
    }

    @Test
    @DisplayName("Scenario 3: Request covered by two active missions, where only one mission fails")
    void testScenario3_RequestCoveredByTwoActiveMissionsOneFailsOtherCoversRemainingDemand() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        depotBeta.setActive(true);
        depotRepository.save(depotBeta);
        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");

        FoodRequest req = createFoodRequest(zoneA, 100, Severity.HIGH);

        // Plan 1 allocating 50
        DeliveryPlan plan1 = new DeliveryPlan();
        plan1.setNotes("Plan 1 (50 units)");
        plan1.setAssignedVehicle(truck1);
        plan1.setApprovalStatus(com.floodrescue.supply.domain.enums.PlanApprovalStatus.APPROVED);
        plan1 = deliveryPlanRepository.save(plan1);

        PlanDepotAllocation pda1 = new PlanDepotAllocation(plan1, depotAlpha, SupplyItemType.FOOD_RATIONS, 50.0, "packets");
        pda1.setReserved(true);
        depotInventoryService.reserveStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0);
        planDepotAllocationRepository.save(pda1);

        DeliveryStop stop1 = new DeliveryStop(plan1, 1, zoneA, DeliveryStopStatus.PENDING, null, "Stop 1");
        stop1 = deliveryStopRepository.save(stop1);
        DeliveryStopAllocation alloc1 = new DeliveryStopAllocation(stop1, req.getRequestId(), SupplyItemType.FOOD_RATIONS, 50.0, 50.0, "packets", "Alloc 1");
        deliveryStopAllocationRepository.save(alloc1);

        // Plan 2 allocating 100 (enough to cover the entire original requirement)
        DeliveryPlan plan2 = new DeliveryPlan();
        plan2.setNotes("Plan 2 (100 units)");
        plan2.setAssignedVehicle(truck2);
        plan2.setApprovalStatus(com.floodrescue.supply.domain.enums.PlanApprovalStatus.APPROVED);
        plan2 = deliveryPlanRepository.save(plan2);

        PlanDepotAllocation pda2 = new PlanDepotAllocation(plan2, depotBeta, SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        pda2.setReserved(true);
        depotInventoryService.reserveStock(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0);
        planDepotAllocationRepository.save(pda2);

        DeliveryStop stop2 = new DeliveryStop(plan2, 1, zoneA, DeliveryStopStatus.PENDING, null, "Stop 2");
        stop2 = deliveryStopRepository.save(stop2);
        DeliveryStopAllocation alloc2 = new DeliveryStopAllocation(stop2, req.getRequestId(), SupplyItemType.FOOD_RATIONS, 100.0, 100.0, "packets", "Alloc 2");
        deliveryStopAllocationRepository.save(alloc2);

        DeliveryMission mission1 = new DeliveryMission(plan1, "Mission 1");
        mission1.dispatch();
        mission1 = deliveryMissionRepository.save(mission1);

        DeliveryMission mission2 = new DeliveryMission(plan2, "Mission 2");
        mission2.dispatch();
        mission2 = deliveryMissionRepository.save(mission2);

        req.setStatus(RequestStatus.ASSIGNED);
        emergencyRequestRepository.save(req);
        priorityManager.remove(req.getRequestId());

        // Stop 1 on Mission 1 fails. But Mission 2 is active and allocates 100 (which >= outstanding demand 100)
        DeliveryStopResponseDTO failedStop = deliveryExecutionService.markStopFailed(
                mission1.getMissionId(), stop1.getStopId(), "Engine fire on truck 1", "OFFICER_3");

        assertEquals(DeliveryStopStatus.FAILED, failedStop.getStatus());

        // Canonical request must NOT be returned to QUEUED because Mission 2 active coverage covers remaining demand
        EmergencyRequest reqInDb = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.ASSIGNED, reqInDb.getStatus(),
                "Request covered by active mission 2 must remain ASSIGNED and not prematurely return to QUEUED");
    }

    @Test
    @DisplayName("Scenario 4: Failed stop with zero verified deliveries preserves zero records")
    void testScenario4_FailedStopWithZeroVerifiedDeliveriesPreservesZeroRecords() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 50, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Scenario 4 Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_4");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck1.getVehicleId(), "OFFICER_4");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_4", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);

        deliveryExecutionService.markStopFailed(mission.getMissionId(), stop.getStopId(), "Flooded road impassable", "OFFICER_4");

        List<DeliveryRecord> records = deliveryRecordRepository.findByDeliveryStopStopId(stop.getStopId());
        assertTrue(records.isEmpty(), "Zero delivery records must exist for a stop that failed before any drops were made");
    }

    @Test
    @DisplayName("Scenario 5: Failed stop with existing verified partial delivery preserves existing delivery record")
    void testScenario5_FailedStopWithExistingVerifiedPartialDeliveryPreservesExistingRecord() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Scenario 5 Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_5");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck1.getVehicleId(), "OFFICER_5");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_5", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);

        deliveryExecutionService.markStopArrived(mission.getMissionId(), stop.getStopId(), "OPERATOR_5");
        deliveryExecutionService.recordDelivery(
                mission.getMissionId(),
                stop.getStopId(),
                new RecordDeliveryRequestDTO(req.getRequestId(), SupplyItemType.FOOD_RATIONS, 30.0, "OPERATOR_5", "First drop 30")
        );

        // Verify partial record exists
        assertEquals(1, deliveryRecordRepository.findByDeliveryStopStopId(stop.getStopId()).size());

        // Now fail stop
        deliveryExecutionService.markStopFailed(mission.getMissionId(), stop.getStopId(), "Flash flood triggered evacuation of relief team", "OFFICER_5");

        List<DeliveryRecord> recordsAfter = deliveryRecordRepository.findByDeliveryStopStopId(stop.getStopId());
        assertEquals(1, recordsAfter.size(), "Pre-existing verified delivery record must be preserved");
        assertEquals(30.0, recordsAfter.get(0).getActualDeliveredQuantity());
    }

    @Test
    @DisplayName("Scenario 6: Resolved request must never be requeued")
    void testScenario6_ResolvedRequestMustNeverBeRequeued() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Scenario 6 Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_6");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck1.getVehicleId(), "OFFICER_6");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_6", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);

        // Manually mark request as RESOLVED beforehand
        req.setStatus(RequestStatus.RESOLVED);
        emergencyRequestRepository.save(req);

        // Fail stop
        deliveryExecutionService.markStopFailed(mission.getMissionId(), stop.getStopId(), "Stop cancelled after alternative aid arrived", "OFFICER_6");

        EmergencyRequest reqInDb = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.RESOLVED, reqInDb.getStatus(), "Resolved request must never transition to QUEUED");
    }

    @Test
    @DisplayName("Scenario 7: Rejected request must never be requeued")
    void testScenario7_RejectedRequestMustNeverBeRequeued() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Scenario 7 Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_7");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck1.getVehicleId(), "OFFICER_7");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_7", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);

        // Manually mark request as REJECTED beforehand
        req.setStatus(RequestStatus.REJECTED);
        emergencyRequestRepository.save(req);

        // Fail stop
        deliveryExecutionService.markStopFailed(mission.getMissionId(), stop.getStopId(), "Invalid request location confirmed unreachable", "OFFICER_7");

        EmergencyRequest reqInDb = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.REJECTED, reqInDb.getStatus(), "Rejected request must never transition to QUEUED");
    }

    @Test
    @DisplayName("Scenario 8: Released stock must not remain logically reserved")
    void testScenario8_ReleasedStockMustNotRemainLogicallyReserved() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 150.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 150, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Scenario 8 Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_8");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck1.getVehicleId(), "OFFICER_8");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_8", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);

        // Verify reserved
        DepotInventory invBefore = depotInventoryService.getInventory(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(150.0, invBefore.getReservedQuantity());

        // Fail stop
        deliveryExecutionService.markStopFailed(mission.getMissionId(), stop.getStopId(), "Landslide on access road", "OFFICER_8");

        // Verify logical reservation in PlanDepotAllocation is cleared
        List<PlanDepotAllocation> pdas = planDepotAllocationRepository.findByDeliveryPlanPlanId(draft.getPlanId());
        assertFalse(pdas.isEmpty());
        for (PlanDepotAllocation pda : pdas) {
            assertEquals(0.0, pda.getRemainingReservedQuantity(), "PDA remaining reserved quantity must be 0");
            assertFalse(pda.isReserved(), "PDA isReserved flag must be false");
        }

        // Verify DepotInventory
        DepotInventory invAfter = depotInventoryService.getInventory(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(0.0, invAfter.getReservedQuantity());
        assertEquals(150.0, invAfter.getAvailableQuantity());
    }

    @Test
    @DisplayName("Scenario 9: Failed stop must appear in Delivery Audit Log with action DELIVERY_STOP_FAILED")
    void testScenario9_FailedStopMustAppearInDeliveryAuditLog() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Scenario 9 Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_9");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck1.getVehicleId(), "OFFICER_9");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_9", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);

        deliveryExecutionService.markStopFailed(mission.getMissionId(), stop.getStopId(), "Flash flood surge blocked crossing", "OFFICER_9");

        List<DeliveryAuditLogResponseDTO> auditLogs = deliveryPlanningService.getDeliveryAuditLogs();
        assertFalse(auditLogs.isEmpty());

        DeliveryAuditLogResponseDTO failedAudit = auditLogs.stream()
                .filter(a -> "DELIVERY_STOP_FAILED".equals(a.getAction()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Expected DELIVERY_STOP_FAILED audit log entry"));

        assertEquals(draft.getPlanId(), failedAudit.getOldPlanId());
        assertEquals("Flash flood surge blocked crossing", failedAudit.getReason());
        assertEquals("OFFICER_9", failedAudit.getActor());
        assertNotNull(failedAudit.getDetails());
        assertTrue(failedAudit.getDetails().contains("Mission #" + mission.getMissionId()));
        assertTrue(failedAudit.getDetails().contains("Stop #" + stop.getStopId()));
        assertTrue(failedAudit.getDetails().contains("Request(s): [" + req.getRequestId() + "]"));
        assertTrue(failedAudit.getDetails().contains("100.0 FOOD_RATIONS"));
    }

    @Test
    @DisplayName("Scenario 10: Failed stop must not create a fake successful DeliveryRecord")
    void testScenario10_FailedStopMustNotCreateFakeSuccessfulDeliveryRecord() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Scenario 10 Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_10");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck1.getVehicleId(), "OFFICER_10");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_10", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);

        long recordsBefore = deliveryRecordRepository.count();

        deliveryExecutionService.markStopFailed(mission.getMissionId(), stop.getStopId(), "Security risk prevented entry", "OFFICER_10");

        long recordsAfter = deliveryRecordRepository.count();
        assertEquals(recordsBefore, recordsAfter, "No DeliveryRecord rows must be created upon stop failure");
    }

    @Test
    @DisplayName("Scenario 11: Request must reappear in Eligible Demands when remaining demand is positive and no other mission covers it")
    void testScenario11_RequestMustReappearInEligibleDemandsWhenRemainingDemandPositive() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, Severity.HIGH);

        // Before plan creation: Request is eligible
        List<EligibleSupplyRequestDTO> eligibleBefore = supplyRequestIntakeService.getEligibleSupplyRequests();
        assertTrue(eligibleBefore.stream().anyMatch(e -> e.getRequestId().equals(req.getRequestId())));

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Scenario 11 Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_11");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck1.getVehicleId(), "OFFICER_11");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_11", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);

        // While dispatched: remaining demand is 0, so excluded from eligible demands
        List<EligibleSupplyRequestDTO> eligibleDuring = supplyRequestIntakeService.getEligibleSupplyRequests();
        assertFalse(eligibleDuring.stream().anyMatch(e -> e.getRequestId().equals(req.getRequestId())),
                "Request must not be in eligible demands while fully covered by active mission");

        // Fail stop
        deliveryExecutionService.markStopFailed(mission.getMissionId(), stop.getStopId(), "River rose above vehicle intake", "OFFICER_11");

        // After failure: Request immediately reappears in eligible demands with remainingDemand = 100.0
        List<EligibleSupplyRequestDTO> eligibleAfter = supplyRequestIntakeService.getEligibleSupplyRequests();
        EligibleSupplyRequestDTO reappeared = eligibleAfter.stream()
                .filter(e -> e.getRequestId().equals(req.getRequestId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Request must reappear in Eligible Demands immediately after stop failure"));

        assertEquals(100.0, reappeared.getRemainingDemand(), "Remaining demand must be 100.0");
        assertEquals(RequestStatus.QUEUED, reappeared.getStatus());
    }

    @Test
    @DisplayName("Scenario 12: Repeated Fail action must throw terminal check and not release stock twice")
    void testScenario12_RepeatedFailActionMustThrowTerminalCheckAndNotReleaseStockTwice() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Scenario 12 Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_12");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck1.getVehicleId(), "OFFICER_12");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_12", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);

        // First failure: succeeds
        deliveryExecutionService.markStopFailed(mission.getMissionId(), stop.getStopId(), "First failure incident", "OFFICER_12");

        DepotInventory invAfterFirstFail = depotInventoryService.getInventory(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(100.0, invAfterFirstFail.getAvailableQuantity());
        assertEquals(0.0, invAfterFirstFail.getReservedQuantity());

        long auditCountAfterFirstFail = deliveryAuditLogRepository.findAll().stream()
                .filter(a -> "DELIVERY_STOP_FAILED".equals(a.getAction()))
                .count();

        // Second failure attempt on same stop: must throw IllegalStateException
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.markStopFailed(mission.getMissionId(), stop.getStopId(), "Second attempt", "OFFICER_12"));

        assertTrue(ex.getMessage().contains("Terminal stops cannot be marked FAILED"));

        // Verify stock is not doubled / released twice
        DepotInventory invAfterSecondAttempt = depotInventoryService.getInventory(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(100.0, invAfterSecondAttempt.getAvailableQuantity(), "Stock must not be released again");
        assertEquals(0.0, invAfterSecondAttempt.getReservedQuantity());

        // Verify no duplicate audit log
        long auditCountAfterSecondAttempt = deliveryAuditLogRepository.findAll().stream()
                .filter(a -> "DELIVERY_STOP_FAILED".equals(a.getAction()))
                .count();
        assertEquals(auditCountAfterFirstFail, auditCountAfterSecondAttempt, "No duplicate audit logs created on rejected second failure");
    }
}

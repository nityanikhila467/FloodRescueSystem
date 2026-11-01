package com.floodrescue.supply.service;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.priority.PriorityManager;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.DeliveryMission;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryRecord;
import com.floodrescue.supply.domain.model.DeliveryStop;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.dto.CreateDeliveryPlanRequestDTO;
import com.floodrescue.supply.dto.DeliveryPlanResponseDTO;
import com.floodrescue.supply.dto.DeliveryStopResponseDTO;
import com.floodrescue.supply.dto.PlanValidationResultDTO;
import com.floodrescue.supply.dto.StopAllocationResponseDTO;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DisplayName("Person 3: DeliveryPlanningService Tests")
class DeliveryPlanningServiceTest {

    @Autowired
    private DeliveryPlanningService deliveryPlanningService;

    @Autowired
    private DepotInventoryService depotInventoryService;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private DeliveryPlanRepository deliveryPlanRepository;

    @Autowired
    private DeliveryStopRepository deliveryStopRepository;

    @Autowired
    private DeliveryStopAllocationRepository deliveryStopAllocationRepository;

    @Autowired
    private PlanDepotAllocationRepository planDepotAllocationRepository;

    @Autowired
    private DeliveryMissionRepository deliveryMissionRepository;

    @Autowired
    private DeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private DeliveryVehicleRepository deliveryVehicleRepository;

    @Autowired
    private DepotRepository depotRepository;

    @Autowired
    private DepotInventoryRepository depotInventoryRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    @Autowired
    private PriorityManager priorityManager;

    @Autowired
    private HistoryRepository historyRepository;

    @Autowired
    private SupplyRequestIntakeService supplyRequestIntakeService;

    private Zone zoneA;
    private Zone zoneB;
    private Depot depotAlpha;
    private Depot depotBeta;

    @BeforeEach
    void setUp() {
        cleanup();

        zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));
        zoneB = zoneRepository.findByZoneName("Zone B")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone B", "MEDIUM", 8000, 1.8)));

        depotAlpha = new Depot("Alpha Logistics Hub", "10 Alpha Blvd", zoneA, true);
        depotAlpha = depotRepository.save(depotAlpha);

        depotBeta = new Depot("Beta Storage Depot", "20 Beta Rd", zoneB, true);
        depotBeta = depotRepository.save(depotBeta);
    }

    @AfterEach
    void tearDown() {
        cleanup();
    }

    private void cleanup() {
        deliveryRecordRepository.deleteAll();
        deliveryMissionRepository.deleteAll();
        deliveryStopAllocationRepository.deleteAll();
        deliveryStopRepository.deleteAll();
        planDepotAllocationRepository.deleteAll();
        deliveryPlanRepository.deleteAll();
        deliveryVehicleRepository.deleteAll();
        depotInventoryRepository.deleteAll();
        depotRepository.deleteAll();

        emergencyRequestRepository.findAll().stream()
                .filter(r -> "PLANNING_TEST".equals(r.getCorrelationId()))
                .forEach(r -> {
                    historyRepository.findByRequestIdOrderByEventTimestampAsc(r.getRequestId())
                            .forEach(historyRepository::delete);
                    emergencyRequestRepository.delete(r);
                });
    }

    private FoodRequest createFoodRequest(Zone zone, int packets, RequestStatus status, Severity severity) {
        FoodRequest req = new FoodRequest(packets, 6, "Standard Rations");
        req.setZone(zone);
        req.setStatus(status);
        req.setSeverity(severity);
        req.setCorrelationId("PLANNING_TEST");
        return emergencyRequestRepository.save(req);
    }

    private WaterRequest createWaterRequest(Zone zone, double litres, RequestStatus status, Severity severity) {
        WaterRequest req = new WaterRequest(litres);
        req.setZone(zone);
        req.setStatus(status);
        req.setSeverity(severity);
        req.setCorrelationId("PLANNING_TEST");
        return emergencyRequestRepository.save(req);
    }

    private MedicalRequest createMedicalRequest(Zone zone, int kits, RequestStatus status, Severity severity) {
        MedicalRequest req = new MedicalRequest(1, 2, kits, "Minor Injuries");
        req.setZone(zone);
        req.setStatus(status);
        req.setSeverity(severity);
        req.setCorrelationId("PLANNING_TEST");
        return emergencyRequestRepository.save(req);
    }

    @Test
    @DisplayName("Create Draft Plan: groups same-zone requests into a single stop and preserves associations")
    void testCreateDraftPlanZoneGrouping() {
        // Stock both depots
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 300.0, "packets");
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.POTABLE_WATER, 500.0, "litres");

        // Two requests in Zone A (one food, one water) -> should merge into 1 stop in Zone A
        FoodRequest foodReq = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);
        WaterRequest waterReq = createWaterRequest(zoneA, 250.0, RequestStatus.QUEUED, Severity.MEDIUM);

        CreateDeliveryPlanRequestDTO request = new CreateDeliveryPlanRequestDTO(
                List.of(foodReq.getRequestId(), waterReq.getRequestId()), "Zone A Combined Supplies");

        DeliveryPlanResponseDTO plan = deliveryPlanningService.createDraftDeliveryPlan(request);

        assertNotNull(plan.getPlanId());
        assertEquals(PlanApprovalStatus.DRAFT, plan.getApprovalStatus());
        assertEquals(1, plan.getTotalPlannedStops(), "Both requests in Zone A must be combined into 1 stop");
        assertEquals(1, plan.getStops().size());

        DeliveryStopResponseDTO stopA = plan.getStops().get(0);
        assertEquals(zoneA.getZoneId(), stopA.getZoneId());
        assertEquals("Zone A", stopA.getZoneName());
        assertEquals(2, stopA.getAllocations().size(), "Stop must hold allocations for both requests");

        // Check allocation details
        StopAllocationResponseDTO foodAlloc = stopA.getAllocations().stream()
                .filter(a -> a.getRequestId().equals(foodReq.getRequestId())).findFirst().orElseThrow();
        assertEquals(100.0, foodAlloc.getPlannedQuantity());
        assertEquals(100.0, foodAlloc.getAllocatedQuantity());
        assertFalse(foodAlloc.isHasShortage());

        StopAllocationResponseDTO waterAlloc = stopA.getAllocations().stream()
                .filter(a -> a.getRequestId().equals(waterReq.getRequestId())).findFirst().orElseThrow();
        assertEquals(250.0, waterAlloc.getPlannedQuantity());
        assertEquals(250.0, waterAlloc.getAllocatedQuantity());
        assertFalse(waterAlloc.isHasShortage());
    }

    @Test
    @DisplayName("Create Draft Plan: multi-zone stops and multi-depot sourcing details preserved")
    void testCreateDraftPlanMultiZoneMultiDepot() {
        // Depot Alpha has 300 food packets, Depot Beta has 200 food packets
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 300.0, "packets");
        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");

        // Request in Zone A (250) and Request in Zone B (150). Total demand = 400 packets
        FoodRequest reqA = createFoodRequest(zoneA, 250, RequestStatus.QUEUED, Severity.HIGH);
        FoodRequest reqB = createFoodRequest(zoneB, 150, RequestStatus.QUEUED, Severity.MEDIUM);

        CreateDeliveryPlanRequestDTO request = new CreateDeliveryPlanRequestDTO(
                List.of(reqA.getRequestId(), reqB.getRequestId()), "Cross-Zone Run");

        DeliveryPlanResponseDTO plan = deliveryPlanningService.createDraftDeliveryPlan(request);

        int totalStops = plan.getSplitPlans() != null && !plan.getSplitPlans().isEmpty()
                ? plan.getSplitPlans().stream().mapToInt(DeliveryPlanResponseDTO::getTotalPlannedStops).sum()
                : plan.getTotalPlannedStops();
        assertEquals(2, totalStops);

        // Multi-depot sourcing details preserved across split plans
        var allDepotAllocs = plan.getSplitPlans() != null && !plan.getSplitPlans().isEmpty()
                ? plan.getSplitPlans().stream().flatMap(p -> p.getDepotAllocations().stream()).toList()
                : plan.getDepotAllocations();
        assertEquals(2, allDepotAllocs.size());
        assertTrue(allDepotAllocs.stream().anyMatch(d -> d.getDepotId().equals(depotAlpha.getDepotId())));
        assertTrue(allDepotAllocs.stream().anyMatch(d -> d.getDepotId().equals(depotBeta.getDepotId())));

        // Verify draft plan does NOT reserve stock in depot inventory
        DepotInventory alphaInv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(300.0, alphaInv.getAvailableQuantity(), "Draft plan must not mutate available quantity");
        assertEquals(0.0, alphaInv.getReservedQuantity(), "Draft plan must not reserve stock");
    }

    @Test
    @DisplayName("Shortage Detection: identifies shortages when total active depot stock is insufficient")
    void testDraftPlanShortageHandling() {
        // Only 50 food packets available across all depots
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0, "packets");

        // Request demands 120 packets
        FoodRequest foodReq = createFoodRequest(zoneA, 120, RequestStatus.QUEUED, Severity.CRITICAL);

        DeliveryPlanResponseDTO plan = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Shortage Test Plan"));

        assertTrue(plan.isHasShortage());
        StopAllocationResponseDTO alloc = plan.getStops().get(0).getAllocations().get(0);
        assertEquals(120.0, alloc.getPlannedQuantity());
        assertEquals(50.0, alloc.getAllocatedQuantity());
        assertTrue(alloc.isHasShortage());
        assertEquals(70.0, alloc.getShortageQuantity());
    }

    @Test
    @DisplayName("Plan Validation: detects missing stops, terminal requests, and stock insufficiency")
    void testValidateDeliveryPlan() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");

        FoodRequest foodReq = createFoodRequest(zoneA, 80, RequestStatus.QUEUED, Severity.HIGH);

        DeliveryPlanResponseDTO plan = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Valid Plan"));

        // Validation passes initially
        PlanValidationResultDTO result = deliveryPlanningService.validateDeliveryPlan(plan.getPlanId());
        assertTrue(result.isValid());
        assertTrue(result.getErrors().isEmpty());

        // Now simulate request being cancelled/rejected out of band
        foodReq.setStatus(RequestStatus.REJECTED);
        emergencyRequestRepository.save(foodReq);

        PlanValidationResultDTO invalidated = deliveryPlanningService.validateDeliveryPlan(plan.getPlanId());
        assertFalse(invalidated.isValid());
        assertTrue(invalidated.getErrors().stream().anyMatch(e -> e.contains("terminal status")));
    }

    @Test
    @DisplayName("Plan Approval: commits two-phase stock reservation and writes audit event without premature ASSIGNED")
    void testApproveDeliveryPlanSuccess() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 120, RequestStatus.QUEUED, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Approval Test"));

        // Approve plan
        DeliveryPlanResponseDTO approved = deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "CAPTAIN_LOGISTICS");

        assertEquals(PlanApprovalStatus.APPROVED, approved.getApprovalStatus());
        assertEquals("CAPTAIN_LOGISTICS", approved.getApprovedBy());
        assertNotNull(approved.getApprovedAt());

        // Verify stock is atomically reserved in depot inventory
        DepotInventory alphaInv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(80.0, alphaInv.getAvailableQuantity());   // 200 - 120
        assertEquals(120.0, alphaInv.getReservedQuantity());

        // Verify canonical request remains QUEUED per Person 1 lifecycle safety (Correction A)
        EmergencyRequest updatedReq = emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, updatedReq.getStatus(), "Canonical request must remain QUEUED on plan approval");

        // Verify informational audit event was recorded in HistoryRepository
        List<RequestEvent> events = historyRepository.findByRequestIdOrderByEventTimestampAsc(foodReq.getRequestId());
        assertFalse(events.isEmpty(), "Audit event must be logged in history");
        assertTrue(events.stream().anyMatch(e -> "SUPPLIES_RESERVED".equals(e.getAction()) && e.getDetails().contains("DeliveryPlan #" + draft.getPlanId())));
    }

    @Test
    @DisplayName("Safety Req 1: Approving a DeliveryPlan does NOT transition canonical requests to ASSIGNED")
    void testPlanApprovalDoesNotTransitionToAssigned() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Safety Test 1"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_A");

        EmergencyRequest inDb = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, inDb.getStatus(), "Canonical request status must remain QUEUED upon plan approval");
        assertNotEquals(RequestStatus.ASSIGNED, inDb.getStatus());
    }

    @Test
    @DisplayName("Safety Req 2: Approving a DeliveryPlan does NOT remove requests from PriorityManager queue")
    void testPlanApprovalDoesNotRemoveFromPriorityManagerQueue() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 50, RequestStatus.QUEUED, Severity.HIGH);
        priorityManager.enqueue(req);

        assertTrue(priorityManager.getQueuedRequests().stream().anyMatch(r -> r.getRequestId().equals(req.getRequestId())),
                "Request must be present in queue before approval");

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Safety Test 2"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_B");

        assertTrue(priorityManager.getQueuedRequests().stream().anyMatch(r -> r.getRequestId().equals(req.getRequestId())),
                "Request must remain in PriorityManager queue after delivery plan approval");
    }

    @Test
    @DisplayName("Safety Req 3: Approving a DeliveryPlan writes informational audit event to request history")
    void testPlanApprovalWritesInformationalAuditEvent() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.POTABLE_WATER, 300.0, "litres");
        WaterRequest req = createWaterRequest(zoneA, 150.0, RequestStatus.QUEUED, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Safety Test 3"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_LOGISTICS");

        List<RequestEvent> events = historyRepository.findByRequestIdOrderByEventTimestampAsc(req.getRequestId());
        assertFalse(events.isEmpty(), "Audit event must be recorded in HistoryRepository");
        RequestEvent event = events.stream()
                .filter(e -> "SUPPLIES_RESERVED".equals(e.getAction()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Expected SUPPLIES_RESERVED audit event"));

        assertEquals("QUEUED", event.getOldStatus());
        assertEquals("QUEUED", event.getNewStatus());
        assertEquals("OFFICER_LOGISTICS", event.getActor());
        assertTrue(event.getDetails().contains("150.0 litres"));
        assertTrue(event.getDetails().contains("DeliveryPlan #" + draft.getPlanId()));
    }

    @Test
    @DisplayName("Safety Req 4: Fully allocated requests retain their original status")
    void testFullyAllocatedRequestRetainsQueuedStatus() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Full Alloc Test"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_C");

        EmergencyRequest inDb = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, inDb.getStatus());
        assertNotEquals(RequestStatus.ASSIGNED, inDb.getStatus());
    }

    @Test
    @DisplayName("Safety Req 5: Partially allocated requests retain their original status")
    void testPartiallyAllocatedRequestRetainsQueuedStatus() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 40.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Partial Alloc Test"));
        assertTrue(draft.isHasShortage());

        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_D");

        EmergencyRequest inDb = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, inDb.getStatus());
        assertNotEquals(RequestStatus.ASSIGNED, inDb.getStatus());
        assertNotEquals(RequestStatus.RESOLVED, inDb.getStatus());
    }

    @Test
    @DisplayName("Safety Req 6: Zero allocated requests retain their original status")
    void testZeroAllocatedRequestRetainsQueuedStatus() {
        // Depot has zero stock for POTABLE_WATER
        WaterRequest req = createWaterRequest(zoneA, 100.0, RequestStatus.QUEUED, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Zero Alloc Test"));
        StopAllocationResponseDTO alloc = draft.getStops().get(0).getAllocations().get(0);
        assertEquals(0.0, alloc.getAllocatedQuantity());
        assertEquals(100.0, alloc.getShortageQuantity());

        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_E");

        EmergencyRequest inDb = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, inDb.getStatus());
        assertNotEquals(RequestStatus.ASSIGNED, inDb.getStatus());
        assertNotEquals(RequestStatus.RESOLVED, inDb.getStatus());
    }

    @Test
    @DisplayName("Safety Req 7: Second DeliveryPlan cannot reserve quantities already reserved by approved plan")
    void testSecondPlanCannotReserveAlreadyReservedQuantities() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req1 = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);

        // Plan 1 requests all 100 packets
        DeliveryPlanResponseDTO plan1 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req1.getRequestId()), "Plan 1"));
        deliveryPlanningService.approveDeliveryPlan(plan1.getPlanId(), "OFFICER_1");

        // Verify remaining demand for req1 is now 0.0 because 100 are reserved in approved plan 1
        assertEquals(0.0, supplyRequestIntakeService.getRemainingDemand(req1.getRequestId()));

        // Plan 2 attempts to plan for the same fully-reserved request -> must be rejected
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                deliveryPlanningService.createDraftDeliveryPlan(
                        new CreateDeliveryPlanRequestDTO(List.of(req1.getRequestId()), "Plan 2")));
        assertTrue(ex.getMessage().contains("no remaining allocatable demand"));

        // A second request req2 in Zone A asking for 50 packets:
        // Since depotAlpha's 100 packets are fully reserved by Plan 1, Plan 2 for req2 will encounter a 100% shortage
        FoodRequest req2 = createFoodRequest(zoneA, 50, RequestStatus.QUEUED, Severity.HIGH);
        DeliveryPlanResponseDTO plan2 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req2.getRequestId()), "Plan 2 for req2"));
        StopAllocationResponseDTO plan2Alloc = plan2.getStops().get(0).getAllocations().get(0);
        assertEquals(50.0, plan2Alloc.getPlannedQuantity());
        assertEquals(0.0, plan2Alloc.getAllocatedQuantity(), "Allocated quantity must be 0 because depot stock is already reserved");
        assertEquals(50.0, plan2Alloc.getShortageQuantity());
    }

    @Test
    @DisplayName("Safety Req 8: Delivered and outstanding reserved quantities are both deducted from remaining demand")
    void testDeliveredAndReservedQuantitiesBothDeductedFromRemainingDemand() {
        // Depot has only 40 packets initially
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 40.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);

        // Simulate 30 packets already delivered
        DeliveryPlan pastPlan = new DeliveryPlan(depotAlpha, null, "Past Route", 5.0, 10.0, "Past Plan");
        DeliveryStop pastStop = new DeliveryStop(1, zoneA, null, "Past Stop");
        pastPlan.addStop(pastStop);
        deliveryPlanRepository.save(pastPlan);

        DeliveryMission mission = new DeliveryMission(pastPlan, "Past Mission");
        deliveryMissionRepository.save(mission);

        DeliveryRecord record = new DeliveryRecord(mission, pastStop, req.getRequestId(),
                SupplyItemType.FOOD_RATIONS, 30.0, 30.0, "DRIVER_1", "Delivered 30");
        deliveryRecordRepository.save(record);

        // Now remaining demand = 100 - 30 = 70
        assertEquals(70.0, supplyRequestIntakeService.getRemainingDemand(req.getRequestId()));

        // Create and approve Plan 1: demand is 70, but depot only has 40, so it allocates 40 (shortage 30)
        DeliveryPlanResponseDTO plan1 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Plan 1 (40 packets)"));
        deliveryPlanningService.approveDeliveryPlan(plan1.getPlanId(), "OFFICER_G");

        // Now remaining demand = 100 - 30 delivered - 40 reserved = 30
        assertEquals(30.0, supplyRequestIntakeService.getRemainingDemand(req.getRequestId()));

        // Restock depot so Plan 2 can allocate the remaining 30
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");

        // Plan 2 now plans for the remaining 30 packets
        DeliveryPlanResponseDTO plan2 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Plan 2 (30 packets)"));
        StopAllocationResponseDTO alloc = plan2.getStops().get(0).getAllocations().get(0);
        assertEquals(30.0, alloc.getPlannedQuantity());
        assertEquals(30.0, alloc.getAllocatedQuantity());
    }

    @Test
    @DisplayName("Safety Req 9: Rejected/expired plan releases stock and allocations are not counted as reserved")
    void testExpiredOrRejectedPlanReleasesReservationsAndAllowsReallocation() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);

        DeliveryPlanResponseDTO plan = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Plan to Expire"));
        deliveryPlanningService.approveDeliveryPlan(plan.getPlanId(), "OFFICER_H");

        // Verify stock is reserved and remaining demand is 0
        DepotInventory invBefore = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(0.0, invBefore.getAvailableQuantity());
        assertEquals(100.0, invBefore.getReservedQuantity());
        assertEquals(0.0, supplyRequestIntakeService.getRemainingDemand(req.getRequestId()));

        // Expire the plan
        DeliveryPlanResponseDTO expired = deliveryPlanningService.expireDeliveryPlan(
                plan.getPlanId(), "Access road blocked", "CHIEF_OFFICER");
        assertEquals(PlanApprovalStatus.EXPIRED, expired.getApprovalStatus());

        // Verify stock is released back to available
        DepotInventory invAfter = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(100.0, invAfter.getAvailableQuantity());
        assertEquals(0.0, invAfter.getReservedQuantity());

        // Remaining demand is restored to 100
        assertEquals(100.0, supplyRequestIntakeService.getRemainingDemand(req.getRequestId()));
    }

    @Test
    @DisplayName("Safety Req 10: Stock reservation failure rolls back entire approval transaction cleanly")
    void testStockReservationFailureRollsBackApprovalTransactionCleanly() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Rollback Test"));

        // Deplete available stock out-of-band by reserving it for something else
        depotInventoryService.reserveStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 60.0);

        // Approval must fail with IllegalStateException
        assertThrows(IllegalStateException.class, () ->
                deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_FAIL"));

        // Plan remains in DRAFT
        DeliveryPlan planInDb = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();
        assertEquals(PlanApprovalStatus.DRAFT, planInDb.getApprovalStatus());

        // Canonical request remains in QUEUED
        EmergencyRequest reqInDb = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, reqInDb.getStatus());
    }

    @Test
    @DisplayName("Safety Req 11: Multiple requests for the same zone are grouped into stops without cross-contamination")
    void testMultipleRequestsInSameZoneGroupedIntoStopsWithoutCrossContamination() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.POTABLE_WATER, 500.0, "litres");

        FoodRequest foodA1 = createFoodRequest(zoneA, 50, RequestStatus.QUEUED, Severity.HIGH);
        FoodRequest foodA2 = createFoodRequest(zoneA, 70, RequestStatus.QUEUED, Severity.HIGH);
        WaterRequest waterA = createWaterRequest(zoneA, 100.0, RequestStatus.QUEUED, Severity.MEDIUM);
        FoodRequest foodB = createFoodRequest(zoneB, 60, RequestStatus.QUEUED, Severity.HIGH);

        DeliveryPlanResponseDTO plan = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(
                        List.of(foodA1.getRequestId(), foodA2.getRequestId(), waterA.getRequestId(), foodB.getRequestId()),
                        "Multi-Zone Multi-Request Test"
                ));

        assertEquals(2, plan.getStops().size(), "There must be exactly 2 stops: 1 for Zone A, 1 for Zone B");

        DeliveryStopResponseDTO stopA = plan.getStops().stream()
                .filter(s -> zoneA.getZoneId().equals(s.getZoneId()))
                .findFirst().orElseThrow();
        assertEquals(3, stopA.getAllocations().size(), "Zone A stop must contain exactly 3 allocations");

        DeliveryStopResponseDTO stopB = plan.getStops().stream()
                .filter(s -> zoneB.getZoneId().equals(s.getZoneId()))
                .findFirst().orElseThrow();
        assertEquals(1, stopB.getAllocations().size(), "Zone B stop must contain exactly 1 allocation");

        // Verify no request from Zone A appears in Zone B
        assertTrue(stopB.getAllocations().stream().allMatch(a -> foodB.getRequestId().equals(a.getRequestId())));
    }

    @Test
    @DisplayName("Safety Req 12: Multiple supply types for same zone/request accounted for without double-counting")
    void testMultipleSupplyTypesForSameRequestOrZoneCorrectlyAccountedWithoutDoubleCounting() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.POTABLE_WATER, 300.0, "litres");
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.MEDICAL_KIT, 50.0, "kits");

        FoodRequest foodReq = createFoodRequest(zoneA, 80, RequestStatus.QUEUED, Severity.HIGH);
        WaterRequest waterReq = createWaterRequest(zoneA, 150.0, RequestStatus.QUEUED, Severity.HIGH);
        MedicalRequest medReq = createMedicalRequest(zoneA, 15, RequestStatus.QUEUED, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(
                        List.of(foodReq.getRequestId(), waterReq.getRequestId(), medReq.getRequestId()),
                        "Multi-Type Test"
                ));

        assertEquals(1, draft.getStops().size());
        DeliveryStopResponseDTO stop = draft.getStops().get(0);
        assertEquals(3, stop.getAllocations().size());

        // Verify each supply item type has correct allocated quantity and unit
        StopAllocationResponseDTO foodAlloc = stop.getAllocations().stream()
                .filter(a -> a.getSupplyItemType() == SupplyItemType.FOOD_RATIONS).findFirst().orElseThrow();
        assertEquals(80.0, foodAlloc.getAllocatedQuantity());
        assertEquals("packets", foodAlloc.getUnit());

        StopAllocationResponseDTO waterAlloc = stop.getAllocations().stream()
                .filter(a -> a.getSupplyItemType() == SupplyItemType.POTABLE_WATER).findFirst().orElseThrow();
        assertEquals(150.0, waterAlloc.getAllocatedQuantity());
        assertEquals("litres", waterAlloc.getUnit());

        StopAllocationResponseDTO medAlloc = stop.getAllocations().stream()
                .filter(a -> a.getSupplyItemType() == SupplyItemType.MEDICAL_KIT).findFirst().orElseThrow();
        assertEquals(15.0, medAlloc.getAllocatedQuantity());
        assertEquals("kits", medAlloc.getUnit());

        // Approve and verify all 3 types are reserved in depot without cross-type interference
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_MULTI");

        DepotInventory foodInv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(80.0, foodInv.getReservedQuantity());

        DepotInventory waterInv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotAlpha.getDepotId(), SupplyItemType.POTABLE_WATER).orElseThrow();
        assertEquals(150.0, waterInv.getReservedQuantity());

        DepotInventory medInv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotAlpha.getDepotId(), SupplyItemType.MEDICAL_KIT).orElseThrow();
        assertEquals(15.0, medInv.getReservedQuantity());
    }

    @Test
    @DisplayName("Plan Approval: rejects approval if depot stock was depleted after draft creation")
    void testApproveDeliveryPlanStockDepletedFails() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Stock Depletion Test"));

        // Deplete stock out-of-band by reserving it for another operation
        depotInventoryService.reserveStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 80.0);

        // Approval must fail validation and NOT commit
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_BOB"));

        assertTrue(ex.getMessage().contains("failed validation"));

        // State remains draft
        DeliveryPlan planInDb = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();
        assertEquals(PlanApprovalStatus.DRAFT, planInDb.getApprovalStatus());
    }

    @Test
    @DisplayName("Plan Rejection: transitions draft plan to REJECTED with documented reason")
    void testRejectDeliveryPlan() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 50, RequestStatus.QUEUED, Severity.LOW);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "To Reject"));

        DeliveryPlanResponseDTO rejected = deliveryPlanningService.rejectDeliveryPlan(
                draft.getPlanId(), "Zone inaccessible due to electrical hazard", "OFFICER_JANE");

        assertEquals(PlanApprovalStatus.REJECTED, rejected.getApprovalStatus());

        // Stock in depot remains completely intact
        DepotInventory inv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(100.0, inv.getAvailableQuantity());
        assertEquals(0.0, inv.getReservedQuantity());
    }
}


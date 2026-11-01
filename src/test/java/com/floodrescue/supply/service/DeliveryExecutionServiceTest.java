package com.floodrescue.supply.service;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.priority.PriorityManager;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.DeliveryStatus;
import com.floodrescue.supply.domain.enums.DeliveryStopStatus;
import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.domain.model.DeliveryMission;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryRecord;
import com.floodrescue.supply.domain.model.DeliveryStop;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.domain.model.PlanDepotAllocation;
import com.floodrescue.supply.dto.CreateDeliveryPlanRequestDTO;
import com.floodrescue.supply.dto.DeliveryMissionResponseDTO;
import com.floodrescue.supply.dto.DeliveryPlanResponseDTO;
import com.floodrescue.supply.dto.DeliveryRecordResponseDTO;
import com.floodrescue.supply.dto.DeliveryStopResponseDTO;
import com.floodrescue.supply.dto.RecordDeliveryRequestDTO;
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
@DisplayName("Person 3: DeliveryExecutionService Tests")
class DeliveryExecutionServiceTest {

    @Autowired
    private DeliveryExecutionService deliveryExecutionService;

    @Autowired
    private DeliveryPlanningService deliveryPlanningService;

    @Autowired
    private VehicleAssignmentService vehicleAssignmentService;

    @Autowired
    private DepotInventoryService depotInventoryService;

    @Autowired
    private RoadNetworkService roadNetworkService;

    @Autowired
    private DeliveryVehicleRepository deliveryVehicleRepository;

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

    private Zone zoneA;
    private Zone zoneB;
    private Depot depotAlpha;
    private Depot depotBeta;
    private DeliveryVehicle truck;

    @BeforeEach
    void setUp() {
        roadNetworkService.resetRoadNetwork();
        cleanup();

        zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));
        zoneB = zoneRepository.findByZoneName("Zone B")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone B", "MEDIUM", 8000, 1.8)));

        depotAlpha = new Depot("Alpha Execution Hub", "100 River Road", zoneA, true);
        depotAlpha = depotRepository.save(depotAlpha);

        depotBeta = new Depot("Beta Supply Point", "200 Harbor Way", zoneB, true);
        depotBeta = depotRepository.save(depotBeta);

        truck = new DeliveryVehicle("EXEC-TRK-01", VehicleType.MEDIUM_TRUCK, 4000.0, 15.0, true, true, "Execution Truck");
        truck = deliveryVehicleRepository.save(truck);
    }

    @AfterEach
    void tearDown() {
        roadNetworkService.resetRoadNetwork();
        cleanup();
    }

    private void cleanup() {
        deliveryPlanRepository.findAll().forEach(p -> {
            p.setAssignedVehicle(null);
            deliveryPlanRepository.save(p);
        });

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
                .filter(r -> "EXEC_TEST".equals(r.getCorrelationId()))
                .forEach(r -> {
                    historyRepository.findByRequestIdOrderByEventTimestampAsc(r.getRequestId())
                            .forEach(historyRepository::delete);
                    priorityManager.remove(r.getRequestId());
                    emergencyRequestRepository.delete(r);
                });
    }

    private FoodRequest createFoodRequest(Zone zone, int packets) {
        FoodRequest req = new FoodRequest(packets, 6, "Standard Rations");
        req.setZone(zone);
        req.setStatus(RequestStatus.QUEUED);
        req.setSeverity(Severity.HIGH);
        req.setCorrelationId("EXEC_TEST");
        FoodRequest saved = emergencyRequestRepository.save(req);
        priorityManager.enqueue(saved);
        return saved;
    }

    private WaterRequest createWaterRequest(Zone zone, double litres) {
        WaterRequest req = new WaterRequest(litres);
        req.setZone(zone);
        req.setStatus(RequestStatus.QUEUED);
        req.setSeverity(Severity.HIGH);
        req.setCorrelationId("EXEC_TEST");
        WaterRequest saved = emergencyRequestRepository.save(req);
        priorityManager.enqueue(saved);
        return saved;
    }

    @Test
    @DisplayName("Dispatch: Successfully dispatch approved plan with assigned vehicle")
    void testDispatchApprovedPlanSuccess() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 200);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Dispatch Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_DISPATCH");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_DISPATCH");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_DISPATCH", "Ready to depart");

        assertNotNull(mission.getMissionId());
        assertEquals("DISPATCHED", mission.getDeliveryStatus());
        assertNotNull(mission.getDispatchTime());
        assertEquals(truck.getVehicleId(), mission.getAssignedVehicleId());

        // Vehicle must be marked unavailable during mission execution
        DeliveryVehicle vehicleInDb = deliveryVehicleRepository.findById(truck.getVehicleId()).orElseThrow();
        assertFalse(vehicleInDb.isAvailable());

        // Canonical request must transition to ASSIGNED upon genuine full dispatch
        FoodRequest updatedReq = (FoodRequest) emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.ASSIGNED, updatedReq.getStatus());
    }

    @Test
    @DisplayName("Dispatch: Reject dispatch for unapproved draft plan")
    void testDispatchRejectedForUnapprovedPlan() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Unapproved Plan"));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_A", "Attempting draft dispatch"));
        assertTrue(ex.getMessage().contains("Only APPROVED delivery plans can be dispatched"));
    }

    @Test
    @DisplayName("Dispatch: Reject dispatch when no vehicle is assigned")
    void testDispatchRejectedForPlanWithoutVehicle() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "No Vehicle Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_A");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_A", "No vehicle"));
        assertTrue(ex.getMessage().contains("without an assigned vehicle"));
    }

    @Test
    @DisplayName("Dispatch: Prevent duplicate mission creation for the same plan")
    void testPreventDuplicateDispatchForSamePlan() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Dup Mission Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_A");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_A");

        deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_A", "First dispatch");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_A", "Second duplicate dispatch"));
        assertTrue(ex.getMessage().contains("already exists"));
    }

    @Test
    @DisplayName("Dispatch: Partially allocated requests remain QUEUED and do not transition to ASSIGNED")
    void testPartiallyAllocatedRequestStaysQueuedAtDispatch() {
        // Stock only 40 packets at depot, while request requires 100
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 40.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Shortage Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_SHORTAGE");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_SHORTAGE");

        deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_SHORTAGE", "Dispatch partial");

        // Request must NOT transition to ASSIGNED; must remain QUEUED
        FoodRequest reqInDb = (FoodRequest) emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, reqInDb.getStatus(), "Partially covered request must remain QUEUED");
    }

    @Test
    @DisplayName("Stop Execution: Strict sequential arrival order enforced across stops")
    void testStopArrivalSequencingEnforced() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 300.0, "packets");
        FoodRequest reqA = createFoodRequest(zoneA, 100);
        FoodRequest reqB = createFoodRequest(zoneB, 100);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqA.getRequestId(), reqB.getRequestId()), "Sequenced Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_SEQ");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_SEQ");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_SEQ", "Dispatched");
        List<DeliveryStopResponseDTO> stops = deliveryExecutionService.getMissionStops(mission.getMissionId());
        assertEquals(2, stops.size());

        DeliveryStopResponseDTO stop1 = stops.get(0);
        DeliveryStopResponseDTO stop2 = stops.get(1);

        // Attempting to arrive at Stop 2 before Stop 1 completes must fail
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.markStopArrived(mission.getMissionId(), stop2.getStopId(), "OPERATOR_1"));
        assertTrue(ex.getMessage().contains("before earlier Stop"));

        // Arriving at Stop 1 succeeds
        DeliveryStopResponseDTO arrived1 = deliveryExecutionService.markStopArrived(mission.getMissionId(), stop1.getStopId(), "OPERATOR_1");
        assertEquals(DeliveryStopStatus.ARRIVED, arrived1.getStatus());
        assertNotNull(arrived1.getActualArrivalTime());

        // Stop 1 arrival transitions Request A to IN_PROGRESS
        FoodRequest reqAInDb = (FoodRequest) emergencyRequestRepository.findById(reqA.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.IN_PROGRESS, reqAInDb.getStatus());
    }

    @Test
    @DisplayName("Delivery Records: Full delivery recording, transactional depot deduction, and request resolution")
    void testRecordDeliveryAndInventoryDeduction() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest reqA = createFoodRequest(zoneA, 100);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqA.getRequestId()), "Delivery Record Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_REC");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_REC");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_REC", "Dispatched");
        List<DeliveryStopResponseDTO> stops = deliveryExecutionService.getMissionStops(mission.getMissionId());
        DeliveryStopResponseDTO stop = stops.get(0);

        deliveryExecutionService.markStopArrived(mission.getMissionId(), stop.getStopId(), "OPERATOR_REC");

        // Record full delivery: 100 packets
        DeliveryRecordResponseDTO record = deliveryExecutionService.recordDelivery(
                mission.getMissionId(),
                stop.getStopId(),
                new RecordDeliveryRequestDTO(reqA.getRequestId(), SupplyItemType.FOOD_RATIONS, 100.0, "OPERATOR_REC", "Delivered directly to camp")
        );

        assertNotNull(record.getDeliveryRecordId());
        assertEquals(100.0, record.getActualDeliveredQuantity());
        assertTrue(record.isFullyDelivered());

        // Depot reserved stock must be deducted
        DepotInventory inv = depotInventoryService.getInventory(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(0.0, inv.getReservedQuantity(), "Reserved inventory must be deducted to 0");
        assertEquals(0.0, inv.getAvailableQuantity(), "Available inventory remains 0");

        // Request must transition to RESOLVED
        FoodRequest resolvedReq = (FoodRequest) emergencyRequestRepository.findById(reqA.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.RESOLVED, resolvedReq.getStatus(), "Request must be RESOLVED upon full delivery");

        // Stop can now be marked DELIVERED
        DeliveryStopResponseDTO deliveredStop = deliveryExecutionService.markStopDelivered(
                mission.getMissionId(), stop.getStopId(), "OFFICER_REC");
        assertEquals(DeliveryStopStatus.DELIVERED, deliveredStop.getStatus());
    }

    @Test
    @DisplayName("Delivery Records: Partial delivery maintains IN_PROGRESS and tracks outstanding balance")
    void testPartialDeliveryMaintainsInProgressAndOutstandingBalance() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.POTABLE_WATER, 500.0, "litres");
        WaterRequest waterReq = createWaterRequest(zoneA, 500.0);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(waterReq.getRequestId()), "Partial Delivery Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_WATER");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_WATER");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_WATER", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);
        deliveryExecutionService.markStopArrived(mission.getMissionId(), stop.getStopId(), "OPERATOR_WATER");

        // First partial drop: 300 of 500 litres
        DeliveryRecordResponseDTO drop1 = deliveryExecutionService.recordDelivery(
                mission.getMissionId(),
                stop.getStopId(),
                new RecordDeliveryRequestDTO(waterReq.getRequestId(), SupplyItemType.POTABLE_WATER, 300.0, "OPERATOR_WATER", "First tank dropped")
        );
        assertEquals(300.0, drop1.getActualDeliveredQuantity());
        assertFalse(drop1.isFullyDelivered());
        assertEquals(200.0, drop1.getUndeliveredQuantity());

        // Request must remain IN_PROGRESS
        WaterRequest intermediateReq = (WaterRequest) emergencyRequestRepository.findById(waterReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.IN_PROGRESS, intermediateReq.getStatus(), "Request must remain IN_PROGRESS during partial delivery");

        // Depot reserved stock: 500 - 300 = 200 remaining reserved
        DepotInventory inv = depotInventoryService.getInventory(depotAlpha.getDepotId(), SupplyItemType.POTABLE_WATER).orElseThrow();
        assertEquals(200.0, inv.getReservedQuantity());
    }

    @Test
    @DisplayName("Delivery Records: Reject over-delivery exceeding original canonical demand")
    void testRejectOverDeliveryExceedingCanonicalDemand() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 50);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Overdelivery Test"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_A");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_A");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_A", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);
        deliveryExecutionService.markStopArrived(mission.getMissionId(), stop.getStopId(), "OPERATOR_A");

        // Demand was 50 packets. Trying to deliver 60 packets must be rejected.
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                deliveryExecutionService.recordDelivery(
                        mission.getMissionId(),
                        stop.getStopId(),
                        new RecordDeliveryRequestDTO(foodReq.getRequestId(), SupplyItemType.FOOD_RATIONS, 60.0, "OPERATOR_A", "Excess delivery")
                ));
        assertTrue(ex.getMessage().contains("exceeds planned stop allocation") || ex.getMessage().contains("exceeds remaining canonical demand"));
    }

    @Test
    @DisplayName("Delivery Records: Prevent duplicate delivery submissions for same stop and request")
    void testRejectDuplicateDeliverySubmission() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Dup Submission Test"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_A");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_A");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_A", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);
        deliveryExecutionService.markStopArrived(mission.getMissionId(), stop.getStopId(), "OPERATOR_A");

        deliveryExecutionService.recordDelivery(
                mission.getMissionId(),
                stop.getStopId(),
                new RecordDeliveryRequestDTO(foodReq.getRequestId(), SupplyItemType.FOOD_RATIONS, 50.0, "OPERATOR_A", "First drop")
        );

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.recordDelivery(
                        mission.getMissionId(),
                        stop.getStopId(),
                        new RecordDeliveryRequestDTO(foodReq.getRequestId(), SupplyItemType.FOOD_RATIONS, 50.0, "OPERATOR_A", "Duplicate drop")
                ));
        assertTrue(ex.getMessage().contains("Delivery has already been recorded"));
    }

    @Test
    @DisplayName("Stop Execution: Prevent marking stop DELIVERED before recording delivery records")
    void testCannotMarkStopDeliveredWithoutRecords() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "No Records Test"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_A");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_A");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_A", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);
        deliveryExecutionService.markStopArrived(mission.getMissionId(), stop.getStopId(), "OPERATOR_A");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.markStopDelivered(mission.getMissionId(), stop.getStopId(), "OFFICER_A"));
        assertTrue(ex.getMessage().contains("before verified delivery records have been saved"));
    }

    @Test
    @DisplayName("Stop Execution: Marking stop FAILED releases unfulfilled reservations and re-queues requests")
    void testMarkStopFailedReleasesReservationsAndRequeuesRequest() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Fail Stop Test"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_A");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_A");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_A", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);
        deliveryExecutionService.markStopArrived(mission.getMissionId(), stop.getStopId(), "OPERATOR_A");

        // Mark stop FAILED
        DeliveryStopResponseDTO failedStop = deliveryExecutionService.markStopFailed(
                mission.getMissionId(), stop.getStopId(), "Camp submerged by sudden flash flood", "OFFICER_A");

        assertEquals(DeliveryStopStatus.FAILED, failedStop.getStatus());
        assertTrue(failedStop.getNotes().contains("Camp submerged by sudden flash flood"));

        // Reserved stock must be released back to available
        DepotInventory inv = depotInventoryService.getInventory(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(0.0, inv.getReservedQuantity(), "Reserved stock must be released on failure");
        assertEquals(100.0, inv.getAvailableQuantity(), "Available stock must be restored to 100");

        // Unfulfilled request must return to QUEUED
        FoodRequest reqInDb = (FoodRequest) emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, reqInDb.getStatus(), "Unfulfilled request must return to QUEUED");
    }

    @Test
    @DisplayName("Mission Lifecycle: Complete mission releases vehicle and transitions plan to COMPLETED")
    void testCompleteMissionReleasesVehicleAndCompletesPlan() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Complete Mission Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_A");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_A");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_A", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);
        deliveryExecutionService.markStopArrived(mission.getMissionId(), stop.getStopId(), "OPERATOR_A");

        deliveryExecutionService.recordDelivery(
                mission.getMissionId(),
                stop.getStopId(),
                new RecordDeliveryRequestDTO(foodReq.getRequestId(), SupplyItemType.FOOD_RATIONS, 100.0, "OPERATOR_A", "Delivered")
        );
        deliveryExecutionService.markStopDelivered(mission.getMissionId(), stop.getStopId(), "OFFICER_A");

        // Complete mission
        DeliveryMissionResponseDTO completedMission = deliveryExecutionService.completeMission(mission.getMissionId(), "OFFICER_A");
        assertEquals("DELIVERED", completedMission.getDeliveryStatus());
        assertNotNull(completedMission.getCompletionTime());

        // Vehicle must be returned to available
        DeliveryVehicle vehicleInDb = deliveryVehicleRepository.findById(truck.getVehicleId()).orElseThrow();
        assertTrue(vehicleInDb.isAvailable(), "Vehicle must be available after mission completion");

        // Plan must be marked COMPLETED
        DeliveryPlan planInDb = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();
        assertEquals(PlanApprovalStatus.COMPLETED, planInDb.getApprovalStatus());
    }

    @Test
    @DisplayName("Mission Lifecycle: Cancel mission releases vehicle, releases all reservations, and re-queues requests")
    void testCancelMissionReleasesVehicleAndRequeuesRequests() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Cancel Mission Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_A");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_A");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_A", "Dispatched");

        // Cancel mission
        DeliveryMissionResponseDTO cancelled = deliveryExecutionService.cancelMission(
                mission.getMissionId(), "Catastrophic land route obstruction", "OFFICER_A");

        assertEquals("CANCELLED", cancelled.getDeliveryStatus());
        assertTrue(cancelled.getNotes().contains("Catastrophic land route obstruction"));

        // Vehicle availability restored
        DeliveryVehicle vehicleInDb = deliveryVehicleRepository.findById(truck.getVehicleId()).orElseThrow();
        assertTrue(vehicleInDb.isAvailable());

        // Plan marked CANCELLED
        DeliveryPlan planInDb = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();
        assertEquals(PlanApprovalStatus.CANCELLED, planInDb.getApprovalStatus());

        // Reserved stock released back to available
        DepotInventory inv = depotInventoryService.getInventory(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(0.0, inv.getReservedQuantity());
        assertEquals(100.0, inv.getAvailableQuantity());

        // Request returned to QUEUED
        FoodRequest reqInDb = (FoodRequest) emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, reqInDb.getStatus());
    }

    @Test
    @DisplayName("Inventory Accounting: Multi-depot sourcing deducts accurately across multiple warehouse reservations")
    void testMultiDepotInventoryDeduction() {
        // Demand: 150 packets. Depot Alpha has 100, Depot Beta has 100.
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");

        FoodRequest foodReq = createFoodRequest(zoneA, 150);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Multi-Depot Deduction Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_MULTI");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_MULTI");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_MULTI", "Dispatched");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);
        deliveryExecutionService.markStopArrived(mission.getMissionId(), stop.getStopId(), "OPERATOR_MULTI");

        // Record delivery of 120 packets (100 from primary depot, 20 from secondary depot)
        deliveryExecutionService.recordDelivery(
                mission.getMissionId(),
                stop.getStopId(),
                new RecordDeliveryRequestDTO(foodReq.getRequestId(), SupplyItemType.FOOD_RATIONS, 120.0, "OPERATOR_MULTI", "Partial multi-depot drop")
        );

        // Alpha depot had 100 reserved -> 100 deducted (remaining reserved 0)
        DepotInventory invAlpha = depotInventoryService.getInventory(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(0.0, invAlpha.getReservedQuantity());

        // Beta depot had 50 reserved -> 20 deducted (remaining reserved 30)
        DepotInventory invBeta = depotInventoryService.getInventory(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(30.0, invBeta.getReservedQuantity());

        // Stop delivered: remaining 30 undelivered packets at stop are released
        deliveryExecutionService.markStopDelivered(mission.getMissionId(), stop.getStopId(), "OFFICER_MULTI");
        invBeta = depotInventoryService.getInventory(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(0.0, invBeta.getReservedQuantity(), "Residual 30 packets on Depot Beta must be released on stop completion");
        assertEquals(80.0, invBeta.getAvailableQuantity(), "Depot Beta available stock must be 100 - 20 deducted = 80");
    }

    private boolean isQueuedInPriorityManager(Long reqId) {
        return priorityManager.getQueuedRequests().stream()
                .anyMatch(r -> r.getRequestId().equals(reqId));
    }

    // =========================================================================
    // FINDING 1 REGRESSION TESTS — MULTI-PLAN ALLOCATION COVERAGE AT DISPATCH
    // =========================================================================

    @Test
    @DisplayName("Finding 1: Request split 50/50 across two plans - dispatching first plan keeps request QUEUED")
    void testMultiPlan_RequestSplit5050_DispatchFirstPlanKeepsQueued() {
        // Request demands 100 packets
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        // Depot Alpha initially has only 50 packets available
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0, "packets");

        // Plan 1 sources 50 packets (partial allocation due to depot stock)
        DeliveryPlanResponseDTO draft1 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan 1 (50 packets)"));
        deliveryPlanningService.approveDeliveryPlan(draft1.getPlanId(), "OFFICER_F1");
        vehicleAssignmentService.assignVehicle(draft1.getPlanId(), truck.getVehicleId(), "OFFICER_F1");

        // Now add 50 more packets to Depot Beta for Plan 2
        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0, "packets");
        DeliveryPlanResponseDTO draft2 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan 2 (50 packets)"));
        deliveryPlanningService.approveDeliveryPlan(draft2.getPlanId(), "OFFICER_F1");

        DeliveryVehicle truck2 = deliveryVehicleRepository.save(
                new DeliveryVehicle("EXEC-TRK-02", VehicleType.MEDIUM_TRUCK, 4000.0, 15.0, true, true, "Execution Truck 2"));
        vehicleAssignmentService.assignVehicle(draft2.getPlanId(), truck2.getVehicleId(), "OFFICER_F1");

        // Dispatch Plan 1 ONLY
        deliveryExecutionService.dispatchPlan(draft1.getPlanId(), "OFFICER_F1", "Departing Plan 1");

        // Plan 2 is APPROVED but NOT DISPATCHED, so it must NOT be counted as dispatched coverage!
        // Committed coverage is only 50 / 100. Request must remain QUEUED in PriorityManager!
        EmergencyRequest reqInDb = emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, reqInDb.getStatus(), "Request must remain QUEUED when only 50% is dispatched");
        assertTrue(isQueuedInPriorityManager(foodReq.getRequestId()), "Request must remain in PriorityManager queue");
    }

    @Test
    @DisplayName("Finding 1: Dispatching second plan satisfies 100% committed coverage and transitions request to ASSIGNED")
    void testMultiPlan_DispatchSecondPlanTransitionsRequestToAssigned() {
        // Request demands 100 packets
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0, "packets");
        DeliveryPlanResponseDTO draft1 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan 1"));
        deliveryPlanningService.approveDeliveryPlan(draft1.getPlanId(), "OFFICER_F1");
        vehicleAssignmentService.assignVehicle(draft1.getPlanId(), truck.getVehicleId(), "OFFICER_F1");

        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0, "packets");
        DeliveryPlanResponseDTO draft2 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan 2"));
        deliveryPlanningService.approveDeliveryPlan(draft2.getPlanId(), "OFFICER_F1");

        DeliveryVehicle truck2 = deliveryVehicleRepository.save(
                new DeliveryVehicle("EXEC-TRK-02", VehicleType.MEDIUM_TRUCK, 4000.0, 15.0, true, true, "Truck 2"));
        vehicleAssignmentService.assignVehicle(draft2.getPlanId(), truck2.getVehicleId(), "OFFICER_F1");

        // Dispatch Plan 1 -> remains QUEUED
        deliveryExecutionService.dispatchPlan(draft1.getPlanId(), "OFFICER_F1", "Departing Plan 1");
        assertEquals(RequestStatus.QUEUED, emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow().getStatus());

        // Dispatch Plan 2 -> total committed coverage is 50 (Mission 1) + 50 (Plan 2) = 100%
        deliveryExecutionService.dispatchPlan(draft2.getPlanId(), "OFFICER_F1", "Departing Plan 2");

        // Request now reaches 100% committed coverage across dispatched missions -> transitions to ASSIGNED!
        EmergencyRequest reqInDb = emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.ASSIGNED, reqInDb.getStatus(), "Request must transition to ASSIGNED when 100% is committed to execution");
        assertFalse(isQueuedInPriorityManager(foodReq.getRequestId()), "Request must be removed from PriorityManager once ASSIGNED");
    }

    @Test
    @DisplayName("Finding 1: Previously delivered quantities plus a later plan transition request to ASSIGNED")
    void testMultiPlan_PreviouslyDeliveredPlusLaterPlan() {
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 40.0, "packets");
        DeliveryPlanResponseDTO draft1 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan 1 (40)"));
        deliveryPlanningService.approveDeliveryPlan(draft1.getPlanId(), "OFFICER_F1");
        vehicleAssignmentService.assignVehicle(draft1.getPlanId(), truck.getVehicleId(), "OFFICER_F1");

        DeliveryMissionResponseDTO mission1 = deliveryExecutionService.dispatchPlan(draft1.getPlanId(), "OFFICER_F1", "Dispatch 1");
        DeliveryStopResponseDTO stop1 = deliveryExecutionService.getMissionStops(mission1.getMissionId()).get(0);
        deliveryExecutionService.markStopArrived(mission1.getMissionId(), stop1.getStopId(), "OPERATOR_F1");

        // Deliver 40 packets
        deliveryExecutionService.recordDelivery(
                mission1.getMissionId(),
                stop1.getStopId(),
                new RecordDeliveryRequestDTO(foodReq.getRequestId(), SupplyItemType.FOOD_RATIONS, 40.0, "OP", "Drop 40")
        );
        deliveryExecutionService.markStopDelivered(mission1.getMissionId(), stop1.getStopId(), "OFFICER_F1");
        deliveryExecutionService.completeMission(mission1.getMissionId(), "OFFICER_F1");

        // Request has 40 delivered, 60 outstanding. completeMission re-queued it to QUEUED!
        EmergencyRequest reqAfterM1 = emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, reqAfterM1.getStatus());

        // Now Plan 2 allocates the remaining 60 packets
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 60.0, "packets");
        DeliveryPlanResponseDTO draft2 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan 2 (60)"));
        deliveryPlanningService.approveDeliveryPlan(draft2.getPlanId(), "OFFICER_F1");
        truck.setAvailable(true);
        deliveryVehicleRepository.save(truck);
        vehicleAssignmentService.assignVehicle(draft2.getPlanId(), truck.getVehicleId(), "OFFICER_F1");

        // Dispatch Plan 2: confirmed delivered (40) + this plan (60) = 100 >= 100!
        deliveryExecutionService.dispatchPlan(draft2.getPlanId(), "OFFICER_F1", "Dispatch 2");

        EmergencyRequest reqAfterM2 = emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.ASSIGNED, reqAfterM2.getStatus(), "Remaining demand fully covered by delivered + dispatched plan");
    }

    @Test
    @DisplayName("Finding 1: Preventing double counting across plans and missions")
    void testMultiPlan_PreventDoubleCountingAcrossPlansAndMissions() {
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0, "packets");
        DeliveryPlanResponseDTO draft1 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan 1"));
        deliveryPlanningService.approveDeliveryPlan(draft1.getPlanId(), "OFFICER_F1");
        vehicleAssignmentService.assignVehicle(draft1.getPlanId(), truck.getVehicleId(), "OFFICER_F1");

        DeliveryMissionResponseDTO mission1 = deliveryExecutionService.dispatchPlan(draft1.getPlanId(), "OFFICER_F1", "Dispatch 1");
        DeliveryStopResponseDTO stop1 = deliveryExecutionService.getMissionStops(mission1.getMissionId()).get(0);
        deliveryExecutionService.markStopArrived(mission1.getMissionId(), stop1.getStopId(), "OPERATOR_F1");

        // In Mission 1, deliver 30 of the 50 packets. (20 remains allocated and undelivered at stop 1)
        deliveryExecutionService.recordDelivery(
                mission1.getMissionId(),
                stop1.getStopId(),
                new RecordDeliveryRequestDTO(foodReq.getRequestId(), SupplyItemType.FOOD_RATIONS, 30.0, "OP", "Drop 30")
        );

        // Now Plan 2 is created for 30 packets
        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS, 30.0, "packets");
        DeliveryPlanResponseDTO draft2 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan 2"));
        deliveryPlanningService.approveDeliveryPlan(draft2.getPlanId(), "OFFICER_F1");

        DeliveryVehicle truck2 = deliveryVehicleRepository.save(
                new DeliveryVehicle("EXEC-TRK-02", VehicleType.MEDIUM_TRUCK, 4000.0, 15.0, true, true, "Truck 2"));
        vehicleAssignmentService.assignVehicle(draft2.getPlanId(), truck2.getVehicleId(), "OFFICER_F1");

        // Dispatch Plan 2:
        // Confirmed delivered: 30
        // Undelivered in Mission 1: 20
        // This plan: 30
        // Total committed: 30 + 20 + 30 = 80 < 100.
        // If double counting occurred (e.g. 50 + 30 + 30 = 110), it would falsely transition to ASSIGNED.
        deliveryExecutionService.dispatchPlan(draft2.getPlanId(), "OFFICER_F1", "Dispatch 2");

        EmergencyRequest reqInDb = emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.IN_PROGRESS, reqInDb.getStatus(), "Must not transition to ASSIGNED because committed coverage is only 80 / 100");
    }

    // =========================================================================
    // FINDING 2 REGRESSION TESTS — PARTIALLY ALLOCATED REQUEST AT STOP ARRIVAL
    // =========================================================================

    @Test
    @DisplayName("Finding 2: Partially allocated request transitions from QUEUED to IN_PROGRESS upon stop arrival")
    void testStopArrival_PartiallyAllocatedRequestTransitionsFromQueuedToInProgress() {
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 40.0, "packets");
        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan Partial"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_F2");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_F2");

        // At dispatch: 40 < 100 -> request remains QUEUED in PriorityManager
        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_F2", "Dispatch");
        assertEquals(RequestStatus.QUEUED, emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow().getStatus());
        assertTrue(isQueuedInPriorityManager(foodReq.getRequestId()));

        // Vehicle arrives at stop
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);
        deliveryExecutionService.markStopArrived(mission.getMissionId(), stop.getStopId(), "OPERATOR_F2");

        // Request must transition to IN_PROGRESS and be removed from PriorityManager!
        EmergencyRequest reqInDb = emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.IN_PROGRESS, reqInDb.getStatus(), "Partially allocated request must enter IN_PROGRESS upon stop arrival");
        assertFalse(isQueuedInPriorityManager(foodReq.getRequestId()), "Request must be removed from PriorityManager during field delivery");
    }

    // =========================================================================
    // FINDING 3 REGRESSION TESTS — PARTIAL DELIVERY AFTER MISSION COMPLETION
    // =========================================================================

    @Test
    @DisplayName("Finding 3: Partially fulfilled request is returned to QUEUED upon mission completion")
    void testCompleteMission_PartialDeliveryRequeuesRequest() {
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 40.0, "packets");
        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_F3");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_F3");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_F3", "Dispatch");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);
        deliveryExecutionService.markStopArrived(mission.getMissionId(), stop.getStopId(), "OPERATOR_F3");

        // Deliver 40 packets (partial)
        deliveryExecutionService.recordDelivery(
                mission.getMissionId(),
                stop.getStopId(),
                new RecordDeliveryRequestDTO(foodReq.getRequestId(), SupplyItemType.FOOD_RATIONS, 40.0, "OP", "Drop 40")
        );
        deliveryExecutionService.markStopDelivered(mission.getMissionId(), stop.getStopId(), "OFFICER_F3");

        // Complete mission
        deliveryExecutionService.completeMission(mission.getMissionId(), "OFFICER_F3");

        // Outstanding demand = 60. No other mission is covering it.
        // Request must return to QUEUED and be re-enqueued into PriorityManager!
        EmergencyRequest reqInDb = emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, reqInDb.getStatus(), "Partially delivered request must return to QUEUED upon mission completion");
        assertTrue(isQueuedInPriorityManager(foodReq.getRequestId()), "Request must be re-enqueued in PriorityManager");
    }

    @Test
    @DisplayName("Finding 3: Outstanding demand covered by another active mission remains IN_PROGRESS on mission completion")
    void testCompleteMission_PartialDeliveryCoveredByAnotherActiveMissionNotRequeued() {
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0, "packets");
        DeliveryPlanResponseDTO draft1 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan 1"));
        deliveryPlanningService.approveDeliveryPlan(draft1.getPlanId(), "OFFICER_F3");
        vehicleAssignmentService.assignVehicle(draft1.getPlanId(), truck.getVehicleId(), "OFFICER_F3");

        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0, "packets");
        DeliveryPlanResponseDTO draft2 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan 2"));
        deliveryPlanningService.approveDeliveryPlan(draft2.getPlanId(), "OFFICER_F3");

        DeliveryVehicle truck2 = deliveryVehicleRepository.save(
                new DeliveryVehicle("EXEC-TRK-02", VehicleType.MEDIUM_TRUCK, 4000.0, 15.0, true, true, "Truck 2"));
        vehicleAssignmentService.assignVehicle(draft2.getPlanId(), truck2.getVehicleId(), "OFFICER_F3");

        DeliveryMissionResponseDTO mission1 = deliveryExecutionService.dispatchPlan(draft1.getPlanId(), "OFFICER_F3", "Dispatch 1");
        DeliveryMissionResponseDTO mission2 = deliveryExecutionService.dispatchPlan(draft2.getPlanId(), "OFFICER_F3", "Dispatch 2");

        DeliveryStopResponseDTO stop1 = deliveryExecutionService.getMissionStops(mission1.getMissionId()).get(0);
        deliveryExecutionService.markStopArrived(mission1.getMissionId(), stop1.getStopId(), "OPERATOR_F3");

        deliveryExecutionService.recordDelivery(
                mission1.getMissionId(),
                stop1.getStopId(),
                new RecordDeliveryRequestDTO(foodReq.getRequestId(), SupplyItemType.FOOD_RATIONS, 50.0, "OP", "Drop 50")
        );
        deliveryExecutionService.markStopDelivered(mission1.getMissionId(), stop1.getStopId(), "OFFICER_F3");

        // Complete Mission 1.
        // Mission 2 is DISPATCHED with 50 units for this request (covering remaining demand).
        deliveryExecutionService.completeMission(mission1.getMissionId(), "OFFICER_F3");

        // Request must NOT be re-queued to QUEUED because Mission 2 is actively delivering the remaining demand!
        EmergencyRequest reqInDb = emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.IN_PROGRESS, reqInDb.getStatus(), "Request must remain IN_PROGRESS while covered by Mission 2");
    }

    // =========================================================================
    // FINDING 5 & 6 REGRESSION TESTS — INVENTORY DEDUCTION OVERFLOW & DUPLICATES
    // =========================================================================

    @Test
    @DisplayName("Finding 6: Insufficient reserved depot stock throws IllegalStateException and aborts delivery record")
    void testInventoryDeductionOverflowGuard_ThrowsExceptionAndRollsBack() {
        FoodRequest foodReq = createFoodRequest(zoneA, 100);

        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_F6");
        vehicleAssignmentService.assignVehicle(draft.getPlanId(), truck.getVehicleId(), "OFFICER_F6");

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(draft.getPlanId(), "OFFICER_F6", "Dispatch");
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStops(mission.getMissionId()).get(0);
        deliveryExecutionService.markStopArrived(mission.getMissionId(), stop.getStopId(), "OPERATOR_F6");

        // Artificially release 90 packets from the plan allocation to simulate insufficient reserved stock (only 10 remaining)
        List<PlanDepotAllocation> allocs = planDepotAllocationRepository.findByDeliveryPlanPlanId(draft.getPlanId());
        PlanDepotAllocation pda = allocs.get(0);
        pda.setAllocatedQuantity(10.0);
        planDepotAllocationRepository.save(pda);

        // Attempt to record delivery of 50 packets (only 10 are reserved in the plan allocations)
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.recordDelivery(
                        mission.getMissionId(),
                        stop.getStopId(),
                        new RecordDeliveryRequestDTO(foodReq.getRequestId(), SupplyItemType.FOOD_RATIONS, 50.0, "OP", "Drop")
                ));

        assertTrue(ex.getMessage().contains("Insufficient reserved depot stock"));

        // Verify zero delivery records saved in database
        assertTrue(deliveryRecordRepository.findByDeliveryStopStopId(stop.getStopId()).isEmpty(),
                "No delivery records must be persisted when depot stock is insufficient");
    }
}


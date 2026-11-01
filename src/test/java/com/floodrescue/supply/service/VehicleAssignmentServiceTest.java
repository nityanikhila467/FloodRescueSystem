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
import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.dto.CreateDeliveryPlanRequestDTO;
import com.floodrescue.supply.dto.DeliveryPlanResponseDTO;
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
@DisplayName("Person 3: VehicleAssignmentService Tests")
class VehicleAssignmentServiceTest {

    @Autowired
    private VehicleAssignmentService vehicleAssignmentService;

    @Autowired
    private DeliveryPlanningService deliveryPlanningService;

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
    private Depot depot;
    private DeliveryVehicle validVehicle;

    @BeforeEach
    void setUp() {
        roadNetworkService.resetRoadNetwork();
        cleanup();

        zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));
        zoneB = zoneRepository.findByZoneName("Zone B")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone B", "MEDIUM", 8000, 1.8)));

        depot = new Depot("Main Fleet Hub", "50 Fleet Way", zoneA, true);
        depot = depotRepository.save(depot);

        validVehicle = new DeliveryVehicle("ASGN-TRK-01", VehicleType.MEDIUM_TRUCK, 3000.0, 10.0, true, true, "Standard Truck");
        validVehicle = deliveryVehicleRepository.save(validVehicle);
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
                .filter(r -> "ASGN_TEST".equals(r.getCorrelationId()))
                .forEach(r -> {
                    historyRepository.findByRequestIdOrderByEventTimestampAsc(r.getRequestId())
                            .forEach(historyRepository::delete);
                    emergencyRequestRepository.delete(r);
                });
    }

    private FoodRequest createFoodRequest(Zone zone, int packets) {
        FoodRequest req = new FoodRequest(packets, 6, "Standard Rations");
        req.setZone(zone);
        req.setStatus(RequestStatus.QUEUED);
        req.setSeverity(Severity.HIGH);
        req.setCorrelationId("ASGN_TEST");
        return emergencyRequestRepository.save(req);
    }

    @Test
    @DisplayName("Assignment: Only APPROVED plans can receive a vehicle")
    void testOnlyApprovedPlansCanReceiveVehicle() {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 80);

        // Create draft plan (DO NOT APPROVE)
        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Draft Unapproved Plan"));
        assertEquals(PlanApprovalStatus.DRAFT, draft.getApprovalStatus());

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                vehicleAssignmentService.assignVehicle(draft.getPlanId(), validVehicle.getVehicleId(), "CAPTAIN_VEHICLE"));

        assertTrue(ex.getMessage().contains("Only APPROVED delivery plans can be assigned a vehicle"));

        // Verify vehicle remains available
        DeliveryVehicle vehicleInDb = deliveryVehicleRepository.findById(validVehicle.getVehicleId()).orElseThrow();
        assertTrue(vehicleInDb.isAvailable());
    }

    @Test
    @DisplayName("Assignment: Unavailable or inactive vehicle cannot be assigned")
    void testUnavailableOrInactiveVehicleCannotBeAssigned() {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 80);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Plan To Assign"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_A");

        // Mark vehicle unavailable
        validVehicle.setAvailable(false);
        deliveryVehicleRepository.save(validVehicle);

        IllegalStateException exUnavailable = assertThrows(IllegalStateException.class, () ->
                vehicleAssignmentService.assignVehicle(draft.getPlanId(), validVehicle.getVehicleId(), "OFFICER_A"));
        assertTrue(exUnavailable.getMessage().contains("currently unavailable"));

        // Mark vehicle inactive
        validVehicle.setActive(false);
        deliveryVehicleRepository.save(validVehicle);

        IllegalStateException exInactive = assertThrows(IllegalStateException.class, () ->
                vehicleAssignmentService.assignVehicle(draft.getPlanId(), validVehicle.getVehicleId(), "OFFICER_A"));
        assertTrue(exInactive.getMessage().contains("is inactive"));
    }

    @Test
    @DisplayName("Assignment: One vehicle cannot serve two active plans simultaneously")
    void testVehicleCannotServeTwoPlansSimultaneously() {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");

        FoodRequest req1 = createFoodRequest(zoneA, 50);
        FoodRequest req2 = createFoodRequest(zoneB, 50);

        DeliveryPlanResponseDTO plan1 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req1.getRequestId()), "Plan 1"));
        deliveryPlanningService.approveDeliveryPlan(plan1.getPlanId(), "OFFICER_1");

        DeliveryPlanResponseDTO plan2 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req2.getRequestId()), "Plan 2"));
        deliveryPlanningService.approveDeliveryPlan(plan2.getPlanId(), "OFFICER_2");

        // Assign vehicle to Plan 1 -> succeeds, marks vehicle unavailable
        vehicleAssignmentService.assignVehicle(plan1.getPlanId(), validVehicle.getVehicleId(), "OFFICER_1");

        DeliveryVehicle vehicleInDb = deliveryVehicleRepository.findById(validVehicle.getVehicleId()).orElseThrow();
        assertFalse(vehicleInDb.isAvailable());

        // Attempting to assign same vehicle to Plan 2 must fail
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                vehicleAssignmentService.assignVehicle(plan2.getPlanId(), validVehicle.getVehicleId(), "OFFICER_2"));

        assertTrue(ex.getMessage().contains("currently unavailable") || ex.getMessage().contains("already assigned"));
    }

    @Test
    @DisplayName("Assignment: Over-capacity assignments are rejected")
    void testOverCapacityAssignmentRejected() {
        // High cargo: 1000 food packets = 500 kg, 1.0 m³
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 1000.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 1000);

        DeliveryPlanResponseDTO plan = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Heavy Plan"));
        deliveryPlanningService.approveDeliveryPlan(plan.getPlanId(), "OFFICER_CAP");

        // Create a light van with max 200 kg capacity (cargo is 500 kg)
        DeliveryVehicle lightVan = deliveryVehicleRepository.save(
                new DeliveryVehicle("VAN-UNDERSIZED", VehicleType.LIGHT_VAN, 200.0, 5.0, true, true, "Undersized"));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                vehicleAssignmentService.assignVehicle(plan.getPlanId(), lightVan.getVehicleId(), "OFFICER_CAP"));

        assertTrue(ex.getMessage().contains("unsuitable"));
        assertTrue(ex.getMessage().contains("exceeds vehicle maximum weight capacity"));

        // Verify van remained available
        DeliveryVehicle vanInDb = deliveryVehicleRepository.findById(lightVan.getVehicleId()).orElseThrow();
        assertTrue(vanInDb.isAvailable());
    }

    @Test
    @DisplayName("Assignment: Invalid routes prevent assignment")
    void testInvalidRoutePreventsAssignment() {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest reqB = createFoodRequest(zoneB, 100);

        DeliveryPlanResponseDTO plan = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqB.getRequestId()), "Blocked Route Assignment"));
        deliveryPlanningService.approveDeliveryPlan(plan.getPlanId(), "OFFICER_BLOCK");

        // Block all roads connecting to Zone B
        roadNetworkService.blockRoad("Zone A", "Zone B", "Flooded highway");
        roadNetworkService.blockRoad("Zone C", "Zone B", "Bridge collapsed");
        roadNetworkService.blockRoad("Zone D", "Zone B", "Blocked");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                vehicleAssignmentService.assignVehicle(plan.getPlanId(), validVehicle.getVehicleId(), "OFFICER_BLOCK"));

        assertTrue(ex.getMessage().contains("Destination route is impassable or blocked"));

        // Verify vehicle remains available
        DeliveryVehicle vInDb = deliveryVehicleRepository.findById(validVehicle.getVehicleId()).orElseThrow();
        assertTrue(vInDb.isAvailable());
    }

    @Test
    @DisplayName("Assignment: Vehicle release restores vehicle availability")
    void testVehicleReleaseRestoresAvailability() {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest req = createFoodRequest(zoneA, 100);

        DeliveryPlanResponseDTO plan = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Release Test Plan"));
        deliveryPlanningService.approveDeliveryPlan(plan.getPlanId(), "OFFICER_REL");

        // Assign vehicle
        vehicleAssignmentService.assignVehicle(plan.getPlanId(), validVehicle.getVehicleId(), "OFFICER_REL");
        DeliveryVehicle vAssigned = deliveryVehicleRepository.findById(validVehicle.getVehicleId()).orElseThrow();
        assertFalse(vAssigned.isAvailable());

        // Release vehicle
        DeliveryPlanResponseDTO releasedPlan = vehicleAssignmentService.releaseVehicle(
                plan.getPlanId(), "Vehicle reassigned to higher priority sector", "OFFICER_REL");

        assertNull(releasedPlan.getAssignedVehicleId());

        // Verify vehicle is available again
        DeliveryVehicle vRestored = deliveryVehicleRepository.findById(validVehicle.getVehicleId()).orElseThrow();
        assertTrue(vRestored.isAvailable());
    }

    @Test
    @DisplayName("Lifecycle Safety: Vehicle assignment does NOT dispatch mission, change request status, or deduct stock")
    void testVehicleAssignmentPreservesLifecycleSafety() {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 120);
        priorityManager.enqueue(foodReq);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Lifecycle Safety Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "CAPTAIN_SAFETY");

        // Assign vehicle
        DeliveryPlanResponseDTO assignedPlan = vehicleAssignmentService.assignVehicle(
                draft.getPlanId(), validVehicle.getVehicleId(), "CAPTAIN_SAFETY");

        assertNotNull(assignedPlan.getAssignedVehicleId());
        assertEquals("ASGN-TRK-01", assignedPlan.getAssignedVehicleRegistration());

        // 1. Verify NO DeliveryMission was created
        assertEquals(0, deliveryMissionRepository.count(), "Zero DeliveryMission entities must exist at assignment");

        // 2. Verify NO DeliveryRecord was created
        assertEquals(0, deliveryRecordRepository.count(), "Zero DeliveryRecord entities must exist at assignment");

        // 3. Verify canonical request status remains QUEUED (NOT ASSIGNED or IN_PROGRESS)
        EmergencyRequest inDb = emergencyRequestRepository.findById(foodReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, inDb.getStatus(), "Canonical request must remain QUEUED");

        // 4. Verify request was NOT removed from PriorityManager queue
        assertTrue(priorityManager.getQueuedRequests().stream().anyMatch(r -> r.getRequestId().equals(foodReq.getRequestId())),
                "Request must remain in PriorityManager queue");

        // 5. Verify inventory reservations remain intact (NOT deducted)
        DepotInventory inv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depot.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(80.0, inv.getAvailableQuantity(), "Available quantity must remain 200 - 120 = 80");
        assertEquals(120.0, inv.getReservedQuantity(), "Reserved quantity must remain 120");
    }
}


package com.floodrescue.supply.service;

import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.dto.CreateDeliveryPlanRequestDTO;
import com.floodrescue.supply.dto.DeliveryPlanResponseDTO;
import com.floodrescue.supply.dto.DeliveryStopResponseDTO;
import com.floodrescue.supply.dto.OptimizedRouteDTO;
import com.floodrescue.supply.dto.PlanDepotAllocationResponseDTO;
import com.floodrescue.supply.dto.RouteStopDTO;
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

/**
 * Integration Tests for Destination-Aware, Distance-Aware Multi-Depot Supply Sourcing.
 * Covers Single-Zone Proximity, Reverse Proximity, Multi-Zone Delivery,
 * Insufficient Stock/Splitting/Shortage, Inventory Reservation Safety, and Unreachable Exclusion.
 */
@SpringBootTest
@DisplayName("Person 3: Distance-Aware Multi-Depot Sourcing Tests")
class DistanceAwareSourcingIntegrationTest {

    @Autowired
    private MultiDepotSourcingService multiDepotSourcingService;

    @Autowired
    private DeliveryPlanningService deliveryPlanningService;

    @Autowired
    private RouteOptimizationService routeOptimizationService;

    @Autowired
    private DepotInventoryService depotInventoryService;

    @Autowired
    private RoadNetworkService roadNetworkService;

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
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private HistoryRepository historyRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    private Zone zoneA;
    private Zone zoneD;
    private Depot depot1;
    private Depot depot2;

    @BeforeEach
    void setUp() {
        roadNetworkService.resetRoadNetwork();
        cleanup();
        setupCanonicalZonesAndDepots();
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
                .filter(r -> "DIST_SOURCING_TEST".equals(r.getCorrelationId()))
                .forEach(r -> {
                    historyRepository.findByRequestIdOrderByEventTimestampAsc(r.getRequestId())
                            .forEach(historyRepository::delete);
                    emergencyRequestRepository.delete(r);
                });
    }

    private void setupCanonicalZonesAndDepots() {
        zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));
        zoneD = zoneRepository.findByZoneName("Zone D")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone D", "CRITICAL", 18000, 3.5)));

        depot1 = new Depot("Depot 1", "100 North Relief Way, Zone A", zoneA, true);
        depot1 = depotRepository.save(depot1);

        depot2 = new Depot("Depot 2", "400 Highland Logistics Blvd, Zone D", zoneD, true);
        depot2 = depotRepository.save(depot2);
    }

    private FoodRequest createFoodRequest(Zone zone, int packets) {
        FoodRequest req = new FoodRequest(packets, 6, "Standard Rations");
        req.setZone(zone);
        req.setStatus(RequestStatus.QUEUED);
        req.setSeverity(Severity.HIGH);
        req.setCorrelationId("DIST_SOURCING_TEST");
        return emergencyRequestRepository.save(req);
    }

    @Test
    @DisplayName("Test A - Single-zone proximity: Zone D demand selects Depot 2 (2 km route, not 28 km)")
    void testSingleZoneProximityZoneD() {
        // Depot 1: Zone A, 500 food packets (28 km away from Zone D)
        depotInventoryService.addStock(depot1.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");
        // Depot 2: Zone D, 400 food packets (2 km away from Zone D)
        depotInventoryService.addStock(depot2.getDepotId(), SupplyItemType.FOOD_RATIONS, 400.0, "packets");

        // Demand: 5 food packets for Zone D
        FoodRequest reqD = createFoodRequest(zoneD, 5);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqD.getRequestId()), "Zone D Proximity Test"));

        assertNotNull(draft);
        assertNotNull(draft.getPlanId());

        // Expected source: Depot 2 (Zone D)
        DeliveryPlan savedPlan = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();
        assertNotNull(savedPlan.getSourceDepot());
        assertEquals(depot2.getDepotId(), savedPlan.getSourceDepot().getDepotId(), "Depot 2 must be selected as source depot");
        assertEquals("Depot 2", savedPlan.getSourceDepot().getDepotName());

        // Depot allocations must only contain Depot 2 with 5 packets
        assertEquals(1, draft.getDepotAllocations().size());
        assertEquals(depot2.getDepotId(), draft.getDepotAllocations().get(0).getDepotId());
        assertEquals(5.0, draft.getDepotAllocations().get(0).getAllocatedQuantity());

        // Expected simulated route: 2 km, not 28 km
        assertEquals(2.0, draft.getEstimatedTotalDistanceKm(), 0.01,
                "Expected route to be 2.0 km from Depot 2, not 28.0 km from Depot 1");
        assertEquals(4.0, draft.getEstimatedTravelTimeMinutes(), 0.01);
        assertTrue(draft.getRouteSummary().contains("Depot 2 -> Zone D"));

        // RouteOptimizationService confirmation
        OptimizedRouteDTO route = routeOptimizationService.optimizeRoute(draft.getPlanId());
        assertTrue(route.isReachable());
        assertEquals(2.0, route.getTotalSimulatedDistanceKm(), 0.01);
        assertEquals(2, route.getOrderedStops().size());
        assertEquals("SOURCE_DEPOT", route.getOrderedStops().get(0).getStopType());
        assertEquals("Depot 2", route.getOrderedStops().get(0).getLocationName());
        assertEquals("ZONE_DELIVERY", route.getOrderedStops().get(1).getStopType());
        assertEquals("Zone D", route.getOrderedStops().get(1).getLocationName());
    }

    @Test
    @DisplayName("Test B - Reverse proximity: Zone A demand prefers Depot 1 (2 km route, not 28 km)")
    void testReverseProximityZoneA() {
        depotInventoryService.addStock(depot1.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");
        depotInventoryService.addStock(depot2.getDepotId(), SupplyItemType.FOOD_RATIONS, 400.0, "packets");

        FoodRequest reqA = createFoodRequest(zoneA, 5);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqA.getRequestId()), "Zone A Proximity Test"));

        assertNotNull(draft);
        DeliveryPlan savedPlan = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();
        assertNotNull(savedPlan.getSourceDepot());
        assertEquals(depot1.getDepotId(), savedPlan.getSourceDepot().getDepotId());
        assertEquals("Depot 1", savedPlan.getSourceDepot().getDepotName());

        assertEquals(1, draft.getDepotAllocations().size());
        assertEquals(depot1.getDepotId(), draft.getDepotAllocations().get(0).getDepotId());
        assertEquals(5.0, draft.getDepotAllocations().get(0).getAllocatedQuantity());

        assertEquals(2.0, draft.getEstimatedTotalDistanceKm(), 0.01);
        assertTrue(draft.getRouteSummary().contains("Depot 1 -> Zone A"));
    }

    @Test
    @DisplayName("Test C - Multi-zone delivery: Zone D case picks optimal single-depot route without Depot 1 -> Depot 2 detour")
    void testMultiZoneDeliveryIntelligentDepots() {
        depotInventoryService.addStock(depot1.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");
        depotInventoryService.addStock(depot2.getDepotId(), SupplyItemType.FOOD_RATIONS, 400.0, "packets");

        FoodRequest reqA = createFoodRequest(zoneA, 10);
        FoodRequest reqD = createFoodRequest(zoneD, 10);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqA.getRequestId(), reqD.getRequestId()), "Cross-Zone Run"));

        assertNotNull(draft);
        assertEquals(2, draft.getSplitPlans().size(), "Candidate B splits into two missions (one per depot)");
        int totalStops = draft.getSplitPlans().stream().mapToInt(DeliveryPlanResponseDTO::getTotalPlannedStops).sum();
        assertEquals(2, totalStops);

        // Verify split routes: Depot 1 serves Zone A (2.0 km), Depot 2 serves Zone D (2.0 km)
        double totalSplitDist = draft.getSplitPlans().stream().mapToDouble(DeliveryPlanResponseDTO::getEstimatedTotalDistanceKm).sum();
        assertEquals(4.0, totalSplitDist, 0.5, "Total split distance (4.0 km) vastly outperforms the 58.5 km detour");
        assertTrue(totalSplitDist < 58.0, "Total distance must be strictly less than the 58.5 km detour");
        assertFalse(draft.getRouteSummary().contains("Depot 2"), "Depot 1 mission must not detour to Depot 2");
    }

    @Test
    @DisplayName("Test D - Insufficient stock: Splits demand across depots and reports shortage accurately")
    void testInsufficientStockSplitAndShortage() {
        // Depot 2: 400 packets (Zone D). Depot 1: 500 packets (Zone A).
        depotInventoryService.addStock(depot2.getDepotId(), SupplyItemType.FOOD_RATIONS, 400.0, "packets");
        depotInventoryService.addStock(depot1.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");

        // Case 1: Demand = 600 packets for Zone D. Neither depot has enough alone.
        // Depot 2 (2 km away) gives 400, Depot 1 (28 km away) gives 200.
        FoodRequest req600 = createFoodRequest(zoneD, 600);
        DeliveryPlanResponseDTO draft600 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req600.getRequestId()), "Split Demand Plan"));

        assertEquals(2, draft600.getDepotAllocations().size());
        // Depot 2 allocated 400 (closer depot allocated full available stock first)
        PlanDepotAllocationResponseDTO allocD2 = draft600.getDepotAllocations().stream()
                .filter(d -> d.getDepotId().equals(depot2.getDepotId())).findFirst().orElseThrow();
        assertEquals(400.0, allocD2.getAllocatedQuantity());
        // Depot 1 allocated 200 (remainder)
        PlanDepotAllocationResponseDTO allocD1 = draft600.getDepotAllocations().stream()
                .filter(d -> d.getDepotId().equals(depot1.getDepotId())).findFirst().orElseThrow();
        assertEquals(200.0, allocD1.getAllocatedQuantity());
        assertFalse(draft600.isHasShortage());

        // Case 2: Combined stock is 900 packets. Demand = 1000 packets for Zone D.
        // Shortage = 100 packets.
        FoodRequest req1000 = createFoodRequest(zoneD, 1000);
        DeliveryPlanResponseDTO draft1000 = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req1000.getRequestId()), "Shortage Plan"));

        assertTrue(draft1000.isHasShortage());
        // Total allocated = 400 (Depot 2) + 500 (Depot 1) = 900
        double totalAllocated = draft1000.getDepotAllocations().stream()
                .mapToDouble(PlanDepotAllocationResponseDTO::getAllocatedQuantity).sum();
        assertEquals(900.0, totalAllocated);
        // Delivery stop allocation shortage check
        DeliveryStopResponseDTO stop = draft1000.getStops().get(0);
        StopAllocationResponseDTO stopAlloc = stop.getAllocations().get(0);
        assertEquals(1000.0, stopAlloc.getPlannedQuantity());
        assertEquals(900.0, stopAlloc.getAllocatedQuantity());
        assertTrue(stopAlloc.isHasShortage());
        assertEquals(100.0, stopAlloc.getShortageQuantity());
    }

    @Test
    @DisplayName("Test E - Inventory safety: Draft does not deduct stock; Approval reserves; Rejection/Expiry releases")
    void testInventorySafetyLifecycle() {
        depotInventoryService.addStock(depot2.getDepotId(), SupplyItemType.FOOD_RATIONS, 400.0, "packets");

        FoodRequest reqD = createFoodRequest(zoneD, 50);

        // 1. Draft creation must NOT deduct or reserve stock
        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqD.getRequestId()), "Safety Test Plan"));

        DepotInventory invBeforeApprove = depotInventoryService.getInventory(depot2.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(400.0, invBeforeApprove.getAvailableQuantity(), "Draft creation must not deduct available quantity");
        assertEquals(0.0, invBeforeApprove.getReservedQuantity(), "Draft creation must not reserve stock");

        // 2. Approval must reserve the exact allocated quantities
        DeliveryPlanResponseDTO approved = deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_SAFE");
        assertEquals(PlanApprovalStatus.APPROVED, approved.getApprovalStatus());

        DepotInventory invAfterApprove = depotInventoryService.getInventory(depot2.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(350.0, invAfterApprove.getAvailableQuantity(), "Approval must decrease available quantity");
        assertEquals(50.0, invAfterApprove.getReservedQuantity(), "Approval must increase reserved quantity");

        // 3. Expiry must release the exact reservation back to available stock
        deliveryPlanningService.expireDeliveryPlan(draft.getPlanId(), "Expired for testing", "OFFICER_SAFE");

        DepotInventory invAfterExpire = depotInventoryService.getInventory(depot2.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(400.0, invAfterExpire.getAvailableQuantity(), "Expiry must restore available quantity");
        assertEquals(0.0, invAfterExpire.getReservedQuantity(), "Expiry must clear reserved quantity");
    }

    @Test
    @DisplayName("Test F - Road Network Blocking: Unreachable depots are excluded from candidate consideration")
    void testUnreachableDepotExclusion() {
        depotInventoryService.addStock(depot1.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");
        depotInventoryService.addStock(depot2.getDepotId(), SupplyItemType.FOOD_RATIONS, 400.0, "packets");

        // Block Depot 2's access link to Zone D
        roadNetworkService.registerLocationIfAbsent("Depot 2", "Zone D");
        roadNetworkService.blockRoad("Depot 2", "Zone D", "Access bridge collapsed");

        // Request 5 food packets for Zone D
        FoodRequest reqD = createFoodRequest(zoneD, 5);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqD.getRequestId()), "Blocked Link Plan"));

        // Depot 2 is unreachable, so Depot 1 must be selected even though Depot 2 is normally closer
        DeliveryPlan savedPlan = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();
        assertNotNull(savedPlan.getSourceDepot());
        assertEquals(depot1.getDepotId(), savedPlan.getSourceDepot().getDepotId());
        assertEquals("Depot 1", savedPlan.getSourceDepot().getDepotName());
        assertEquals(1, draft.getDepotAllocations().size());
        assertEquals(depot1.getDepotId(), draft.getDepotAllocations().get(0).getDepotId());
    }
}

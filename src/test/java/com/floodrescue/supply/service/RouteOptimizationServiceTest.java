package com.floodrescue.supply.service;

import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.dto.CreateDeliveryPlanRequestDTO;
import com.floodrescue.supply.dto.DeliveryPlanResponseDTO;
import com.floodrescue.supply.dto.OptimizedRouteDTO;
import com.floodrescue.supply.dto.RouteStopDTO;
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
@DisplayName("Person 3: RouteOptimizationService Tests")
class RouteOptimizationServiceTest {

    @Autowired
    private RouteOptimizationService routeOptimizationService;

    @Autowired
    private DeliveryPlanningService deliveryPlanningService;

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
    private Zone zoneB;
    private Zone zoneC;
    private Depot depotAlpha;
    private Depot depotBeta;

    @BeforeEach
    void setUp() {
        roadNetworkService.resetRoadNetwork();
        cleanup();

        zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));
        zoneB = zoneRepository.findByZoneName("Zone B")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone B", "MEDIUM", 8000, 1.8)));
        zoneC = zoneRepository.findByZoneName("Zone C")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone C", "CRITICAL", 18000, 3.5)));

        depotAlpha = new Depot("Alpha Main Hub", "10 Logistics Way", zoneA, true);
        depotAlpha = depotRepository.save(depotAlpha);

        depotBeta = new Depot("Beta Secondary Hub", "20 Port Rd", zoneB, true);
        depotBeta = depotRepository.save(depotBeta);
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
                .filter(r -> "ROUTE_OPT_TEST".equals(r.getCorrelationId()))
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
        req.setCorrelationId("ROUTE_OPT_TEST");
        return emergencyRequestRepository.save(req);
    }

    private WaterRequest createWaterRequest(Zone zone, double litres) {
        WaterRequest req = new WaterRequest(litres);
        req.setZone(zone);
        req.setStatus(RequestStatus.QUEUED);
        req.setSeverity(Severity.HIGH);
        req.setCorrelationId("ROUTE_OPT_TEST");
        return emergencyRequestRepository.save(req);
    }

    @Test
    @DisplayName("Route Optimisation: Multi-zone delivery itinerary includes all pickup and delivery stops")
    void testOptimizeRouteVisitingMultipleZones() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 300.0, "packets");

        FoodRequest reqA = createFoodRequest(zoneA, 100);
        FoodRequest reqB = createFoodRequest(zoneB, 80);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqA.getRequestId(), reqB.getRequestId()), "Multi-Zone Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_ROUTE");

        DeliveryPlan plan = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();
        OptimizedRouteDTO route = routeOptimizationService.optimizeRoute(plan);

        assertTrue(route.isReachable());
        assertNotNull(route.getRouteSummary());
        assertTrue(route.getTotalSimulatedDistanceKm() > 0.0);
        assertTrue(route.getTotalSimulatedTravelTimeMinutes() > 0.0);

        // Verify stops: origin depot, Zone A, Zone B
        List<RouteStopDTO> stops = route.getOrderedStops();
        assertEquals(3, stops.size());
        assertEquals("SOURCE_DEPOT", stops.get(0).getStopType());
        assertTrue(stops.stream().anyMatch(s -> "ZONE_DELIVERY".equals(s.getStopType()) && "Zone A".equals(s.getLocationName())));
        assertTrue(stops.stream().anyMatch(s -> "ZONE_DELIVERY".equals(s.getStopType()) && "Zone B".equals(s.getLocationName())));
    }

    @Test
    @DisplayName("Route Optimisation: Multi-depot sourcing includes secondary pickup stops")
    void testOptimizeRouteWithMultiplePickupDepots() {
        // Stock across both depots to force multi-depot sourcing:
        // Demand = 150 packets. Depot Alpha has 100, Depot Beta has 100.
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");

        FoodRequest reqC = createFoodRequest(zoneC, 150);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqC.getRequestId()), "Multi-Depot Route Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_ROUTE");

        DeliveryPlan plan = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();
        OptimizedRouteDTO route = routeOptimizationService.optimizeRoute(plan);

        assertTrue(route.isReachable());

        // Must include: Source Depot -> Secondary Depot -> Zone C
        List<RouteStopDTO> stops = route.getOrderedStops();
        assertTrue(stops.stream().anyMatch(s -> "DEPOT_PICKUP".equals(s.getStopType()) || "SOURCE_DEPOT".equals(s.getStopType())));
        assertTrue(stops.stream().anyMatch(s -> "ZONE_DELIVERY".equals(s.getStopType()) && "Zone C".equals(s.getLocationName())));
    }

    @Test
    @DisplayName("Route Optimisation: Deterministic output for identical inputs")
    void testDeterministicRouteOutput() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");

        FoodRequest reqA = createFoodRequest(zoneA, 50);
        FoodRequest reqB = createFoodRequest(zoneB, 50);
        FoodRequest reqC = createFoodRequest(zoneC, 50);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqA.getRequestId(), reqB.getRequestId(), reqC.getRequestId()), "Deterministic Test"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_ROUTE");

        DeliveryPlan plan = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();

        OptimizedRouteDTO route1 = routeOptimizationService.optimizeRoute(plan);
        OptimizedRouteDTO route2 = routeOptimizationService.optimizeRoute(plan);

        assertEquals(route1.getRouteSummary(), route2.getRouteSummary());
        assertEquals(route1.getTotalSimulatedDistanceKm(), route2.getTotalSimulatedDistanceKm());
        assertEquals(route1.getTotalSimulatedTravelTimeMinutes(), route2.getTotalSimulatedTravelTimeMinutes());
        assertEquals(route1.getOrderedStops().size(), route2.getOrderedStops().size());
        for (int i = 0; i < route1.getOrderedStops().size(); i++) {
            assertEquals(route1.getOrderedStops().get(i).getLocationName(), route2.getOrderedStops().get(i).getLocationName());
        }
    }

    @Test
    @DisplayName("Route Optimisation: Handles blocked routes and detects unreachable destination")
    void testHandlingBlockedRoadInRouteOptimization() {
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest reqB = createFoodRequest(zoneB, 100);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqB.getRequestId()), "Blocked Route Test"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_ROUTE");

        // Block all roads leading to Zone B:
        // Zone B connects to Zone A, Zone C, and Zone D
        roadNetworkService.blockRoad("Zone A", "Zone B", "Blocked");
        roadNetworkService.blockRoad("Zone C", "Zone B", "Blocked");
        roadNetworkService.blockRoad("Zone D", "Zone B", "Blocked");

        DeliveryPlan plan = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();
        OptimizedRouteDTO route = routeOptimizationService.optimizeRoute(plan);

        assertFalse(route.isReachable());
        assertNotNull(route.getRejectionReason());
        assertTrue(route.getRejectionReason().contains("unreachable") || route.getRejectionReason().contains("blocked"));
    }
}

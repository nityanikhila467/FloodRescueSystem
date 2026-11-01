package com.floodrescue.supply.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.DeliveryStatus;
import com.floodrescue.supply.domain.enums.DeliveryStopStatus;
import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.domain.model.DeliveryMission;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryStop;
import com.floodrescue.supply.domain.model.DeliveryStopAllocation;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.PlanDepotAllocation;
import com.floodrescue.supply.repository.DeliveryMissionRepository;
import com.floodrescue.supply.repository.DeliveryPlanRepository;
import com.floodrescue.supply.repository.DeliveryRecordRepository;
import com.floodrescue.supply.repository.DeliveryStopAllocationRepository;
import com.floodrescue.supply.repository.DeliveryStopRepository;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import com.floodrescue.supply.repository.DepotInventoryRepository;
import com.floodrescue.supply.repository.DepotRepository;
import com.floodrescue.supply.repository.PlanDepotAllocationRepository;
import com.floodrescue.supply.service.RoadNetworkService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Operations Map Active Supply Delivery Routes Integration Tests")
class SupplyOperationsMapIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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
    private DepotRepository depotRepository;

    @Autowired
    private DepotInventoryRepository depotInventoryRepository;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    @Autowired
    private RoadNetworkService roadNetworkService;

    private Zone zoneA;
    private Zone zoneB;
    private Zone zoneC;
    private Zone zoneD;

    private Depot depot1;
    private Depot depot2;

    private DeliveryVehicle truck1;
    private DeliveryVehicle truck2;

    @BeforeEach
    void setUp() {
        tearDown();

        zoneA = zoneRepository.save(new Zone("Zone A", "HIGH", 20, 2.5));
        zoneB = zoneRepository.save(new Zone("Zone B", "CRITICAL", 15, 3.2));
        zoneC = zoneRepository.save(new Zone("Zone C", "MEDIUM", 10, 1.2));
        zoneD = zoneRepository.save(new Zone("Zone D", "LOW", 25, 0.8));

        depot1 = depotRepository.save(new Depot("Depot 1", "100 North Relief Way", zoneA, true));
        depot2 = depotRepository.save(new Depot("Depot 2", "400 Highland Logistics Blvd", zoneD, true));

        truck1 = deliveryVehicleRepository.save(new DeliveryVehicle("TRUCK-MAP-01", VehicleType.HEAVY_CARGO_TRUCK, 3500.0, 18.0, true, true, "Heavy Cargo Truck Alpha"));
        truck2 = deliveryVehicleRepository.save(new DeliveryVehicle("VAN-MAP-02", VehicleType.LIGHT_VAN, 1500.0, 8.0, true, true, "Rapid Response Van Beta"));

        roadNetworkService.resetRoadNetwork();
    }

    @AfterEach
    void tearDown() {
        deliveryRecordRepository.deleteAll();
        deliveryMissionRepository.deleteAll();
        deliveryStopAllocationRepository.deleteAll();
        deliveryStopRepository.deleteAll();
        planDepotAllocationRepository.deleteAll();
        deliveryPlanRepository.deleteAll();
        deliveryVehicleRepository.deleteAll();
        depotInventoryRepository.deleteAll();
        depotRepository.deleteAll();
        emergencyRequestRepository.deleteAll();
        zoneRepository.deleteAll();
        roadNetworkService.resetRoadNetwork();
    }

    // =========================================================================
    // SCENARIO 1: No active rescue or supply missions
    // =========================================================================
    @Test
    @DisplayName("Scenario 1: No active missions returns empty supply map list and empty active rescue list")
    void testScenario1_noActiveMissions_returnsEmptyState() throws Exception {
        mockMvc.perform(get("/api/supply-operations/missions/active-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/rescue-operations/map/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes", not(empty())))
                .andExpect(jsonPath("$.edges", not(empty())));
    }

    // =========================================================================
    // SCENARIO 2: Existing rescue map data endpoint remains intact and operational
    // =========================================================================
    @Test
    @DisplayName("Scenario 2: Existing Operations Map data endpoint returns canonical nodes and waterway edges")
    void testScenario2_rescueOperationsMapEndpoint_intact() throws Exception {
        mockMvc.perform(get("/api/rescue-operations/map/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes", hasSize(greaterThanOrEqualTo(7))))
                .andExpect(jsonPath("$.edges", hasSize(greaterThanOrEqualTo(10))))
                .andExpect(jsonPath("$.totalBlockedEdges", greaterThanOrEqualTo(0)));
    }

    // =========================================================================
    // SCENARIO 3: One active supply mission (DISPATCHED)
    // =========================================================================
    @Test
    @DisplayName("Scenario 3: One active DISPATCHED supply mission shows depot-to-zone journey and vehicle info")
    void testScenario3_oneActiveDispatchedSupplyMission() throws Exception {
        DeliveryPlan plan = new DeliveryPlan(depot1, truck1, "Depot 1 -> Zone A", 12.5, 18.0, "Test Dispatch Plan");
        plan.setApprovalStatus(PlanApprovalStatus.APPROVED);
        plan = deliveryPlanRepository.save(plan);

        DeliveryStop stop1 = deliveryStopRepository.save(new DeliveryStop(plan, 1, zoneA, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(1), "Drop 1"));

        DeliveryMission mission = new DeliveryMission(plan, "Active run 1");
        mission.dispatch();
        mission = deliveryMissionRepository.save(mission);

        mockMvc.perform(get("/api/supply-operations/missions/active-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].missionId", is(mission.getMissionId().intValue())))
                .andExpect(jsonPath("$[0].planId", is(plan.getPlanId().intValue())))
                .andExpect(jsonPath("$[0].deliveryStatus", is("DISPATCHED")))
                .andExpect(jsonPath("$[0].assignedVehicleRegistration", is("TRUCK-MAP-01")))
                .andExpect(jsonPath("$[0].assignedVehicleType", is("HEAVY_CARGO_TRUCK")))
                .andExpect(jsonPath("$[0].startDepotNames[0]", is("Depot 1")))
                .andExpect(jsonPath("$[0].startDepotNodeKeys[0]", is("DEPOT_1")))
                .andExpect(jsonPath("$[0].waypoints", hasItem("DEPOT_1")))
                .andExpect(jsonPath("$[0].waypoints", hasItem("ZONE_1")))
                .andExpect(jsonPath("$[0].markerPosition.stage", is("DISPATCHED")));
    }

    // =========================================================================
    // SCENARIO 4: Multi-stop delivery with ordered sequence and supplies allocated
    // =========================================================================
    @Test
    @DisplayName("Scenario 4: Multi-stop supply mission shows ordered zones and allocated food, water, medical items")
    void testScenario4_multiStopDelivery_withAllocations() throws Exception {
        FoodRequest reqFood = new FoodRequest(40, 6, "Standard");
        reqFood.setContactName("Alpha Family");
        reqFood.setContactPhone("9999999999");
        reqFood.setDescription("Monitored Zone A");
        reqFood.setPeopleAffected(5);
        reqFood.setSeverity(Severity.HIGH);
        reqFood.setZone(zoneA);
        reqFood = emergencyRequestRepository.save(reqFood);

        DeliveryPlan plan = new DeliveryPlan(depot1, truck1, "Depot 1 -> Zone A -> Zone B -> Zone D", 45.0, 65.0, "Multi-stop plan");
        plan.setApprovalStatus(PlanApprovalStatus.APPROVED);
        plan = deliveryPlanRepository.save(plan);

        // Stops: Stop 1 = Zone A, Stop 2 = Zone B, Stop 3 = Zone D
        DeliveryStop stop1 = deliveryStopRepository.save(new DeliveryStop(plan, 1, zoneA, DeliveryStopStatus.ARRIVED, LocalDateTime.now().plusMinutes(20), "Stop 1"));
        DeliveryStop stop2 = deliveryStopRepository.save(new DeliveryStop(plan, 2, zoneB, DeliveryStopStatus.PENDING, LocalDateTime.now().plusMinutes(45), "Stop 2"));
        DeliveryStop stop3 = deliveryStopRepository.save(new DeliveryStop(plan, 3, zoneD, DeliveryStopStatus.PENDING, LocalDateTime.now().plusMinutes(80), "Stop 3"));

        // Allocation for Stop 1
        DeliveryStopAllocation alloc1 = new DeliveryStopAllocation(stop1, reqFood.getRequestId(), SupplyItemType.FOOD_RATIONS, 40.0, 40.0, "packets", "All rations allocated");
        deliveryStopAllocationRepository.save(alloc1);

        DeliveryMission mission = new DeliveryMission(plan, "Multi-zone dispatch");
        mission.dispatch();
        mission.markInTransit();
        mission = deliveryMissionRepository.save(mission);

        mockMvc.perform(get("/api/supply-operations/missions/active-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].missionId", is(mission.getMissionId().intValue())))
                .andExpect(jsonPath("$[0].deliveryStatus", is("IN_TRANSIT")))
                .andExpect(jsonPath("$[0].totalStops", is(3)))
                .andExpect(jsonPath("$[0].pendingStops", is(3))) // 1 ARRIVED + 2 PENDING
                .andExpect(jsonPath("$[0].stops[0].stopSequence", is(1)))
                .andExpect(jsonPath("$[0].stops[0].zoneName", is("Zone A")))
                .andExpect(jsonPath("$[0].stops[0].zoneNodeKey", is("ZONE_1")))
                .andExpect(jsonPath("$[0].stops[0].status", is("ARRIVED")))
                .andExpect(jsonPath("$[0].stops[0].foodAllocated", is(40.0)))
                .andExpect(jsonPath("$[0].stops[1].stopSequence", is(2)))
                .andExpect(jsonPath("$[0].stops[1].zoneName", is("Zone B")))
                .andExpect(jsonPath("$[0].stops[1].zoneNodeKey", is("ZONE_2")))
                .andExpect(jsonPath("$[0].stops[2].stopSequence", is(3)))
                .andExpect(jsonPath("$[0].stops[2].zoneName", is("Zone D")))
                .andExpect(jsonPath("$[0].stops[2].zoneNodeKey", is("ZONE_4")))
                .andExpect(jsonPath("$[0].routeSummary", containsString("Zone A")))
                .andExpect(jsonPath("$[0].routeSummary", containsString("Zone B")))
                .andExpect(jsonPath("$[0].routeSummary", containsString("Zone D")))
                .andExpect(jsonPath("$[0].markerPosition.stage", is("ARRIVED")));
    }

    // =========================================================================
    // SCENARIO 5: Multiple active supply missions displayed simultaneously
    // =========================================================================
    @Test
    @DisplayName("Scenario 5: Multiple active supply missions are both returned without overwriting")
    void testScenario5_multipleActiveSupplyMissions() throws Exception {
        DeliveryPlan plan1 = new DeliveryPlan(depot1, truck1, "Depot 1 -> Zone A", 12.0, 18.0, "Run 1");
        plan1.setApprovalStatus(PlanApprovalStatus.APPROVED);
        plan1 = deliveryPlanRepository.save(plan1);
        deliveryStopRepository.save(new DeliveryStop(plan1, 1, zoneA, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(1), "Stop A"));

        DeliveryMission mission1 = new DeliveryMission(plan1, "Mission 1");
        mission1.dispatch();
        deliveryMissionRepository.save(mission1);

        DeliveryPlan plan2 = new DeliveryPlan(depot2, truck2, "Depot 2 -> Zone D", 10.0, 15.0, "Run 2");
        plan2.setApprovalStatus(PlanApprovalStatus.APPROVED);
        plan2 = deliveryPlanRepository.save(plan2);
        deliveryStopRepository.save(new DeliveryStop(plan2, 1, zoneD, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(1), "Stop D"));

        DeliveryMission mission2 = new DeliveryMission(plan2, "Mission 2");
        mission2.dispatch();
        mission2.markInTransit();
        deliveryMissionRepository.save(mission2);

        mockMvc.perform(get("/api/supply-operations/missions/active-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].missionId", is(mission1.getMissionId().intValue())))
                .andExpect(jsonPath("$[0].assignedVehicleRegistration", is("TRUCK-MAP-01")))
                .andExpect(jsonPath("$[0].startDepotNames[0]", is("Depot 1")))
                .andExpect(jsonPath("$[0].startDepotNodeKeys[0]", is("DEPOT_1")))
                .andExpect(jsonPath("$[0].waypoints[0]", is("DEPOT_1")))
                .andExpect(jsonPath("$[0].waypoints[1]", is("ZONE_1")))
                .andExpect(jsonPath("$[1].missionId", is(mission2.getMissionId().intValue())))
                .andExpect(jsonPath("$[1].assignedVehicleRegistration", is("VAN-MAP-02")))
                .andExpect(jsonPath("$[1].startDepotNames[0]", is("Depot 2")))
                .andExpect(jsonPath("$[1].startDepotNodeKeys[0]", is("DEPOT_2")))
                .andExpect(jsonPath("$[1].waypoints[0]", is("DEPOT_2")))
                .andExpect(jsonPath("$[1].waypoints[1]", is("ZONE_4")));
    }

    // =========================================================================
    // SPECIFIC VERIFICATION: Required 4 Depot Routing Scenarios
    // =========================================================================
    @Test
    @DisplayName("Depot Scenario 1: Depot 1 -> Zone A produces direct canonical waypoints [DEPOT_1, ZONE_1]")
    void testDepotScenario1_depot1ToZoneA() throws Exception {
        DeliveryPlan plan = new DeliveryPlan(depot1, truck1, "Depot 1 -> Zone A", 2.0, 4.0, "Depot 1 to Zone A Run");
        plan.setApprovalStatus(PlanApprovalStatus.APPROVED);
        plan = deliveryPlanRepository.save(plan);
        deliveryStopRepository.save(new DeliveryStop(plan, 1, zoneA, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(1), "Stop A"));

        DeliveryMission mission = new DeliveryMission(plan, "Mission D1-ZA");
        mission.dispatch();
        deliveryMissionRepository.save(mission);

        mockMvc.perform(get("/api/supply-operations/missions/active-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].startDepotNames[0]", is("Depot 1")))
                .andExpect(jsonPath("$[0].startDepotNodeKeys[0]", is("DEPOT_1")))
                .andExpect(jsonPath("$[0].waypoints", hasSize(2)))
                .andExpect(jsonPath("$[0].waypoints[0]", is("DEPOT_1")))
                .andExpect(jsonPath("$[0].waypoints[1]", is("ZONE_1")))
                .andExpect(jsonPath("$[0].totalDistanceKm", is(2.0)))
                .andExpect(jsonPath("$[0].totalTravelTimeMinutes", is(4.0)));
    }

    @Test
    @DisplayName("Depot Scenario 2: Depot 2 -> Zone D produces direct canonical waypoints [DEPOT_2, ZONE_4]")
    void testDepotScenario2_depot2ToZoneD() throws Exception {
        DeliveryPlan plan = new DeliveryPlan(depot2, truck2, "Depot 2 -> Zone D", 2.0, 4.0, "Depot 2 to Zone D Run");
        plan.setApprovalStatus(PlanApprovalStatus.APPROVED);
        plan = deliveryPlanRepository.save(plan);
        deliveryStopRepository.save(new DeliveryStop(plan, 1, zoneD, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(1), "Stop D"));

        DeliveryMission mission = new DeliveryMission(plan, "Mission D2-ZD");
        mission.dispatch();
        deliveryMissionRepository.save(mission);

        mockMvc.perform(get("/api/supply-operations/missions/active-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].startDepotNames[0]", is("Depot 2")))
                .andExpect(jsonPath("$[0].startDepotNodeKeys[0]", is("DEPOT_2")))
                .andExpect(jsonPath("$[0].waypoints", hasSize(2)))
                .andExpect(jsonPath("$[0].waypoints[0]", is("DEPOT_2")))
                .andExpect(jsonPath("$[0].waypoints[1]", is("ZONE_4")))
                .andExpect(jsonPath("$[0].totalDistanceKm", is(2.0)))
                .andExpect(jsonPath("$[0].totalTravelTimeMinutes", is(4.0)));
    }

    @Test
    @DisplayName("Depot Scenario 3: Depot 1 -> Zone A -> Zone B produces multi-stop canonical waypoints [DEPOT_1, ZONE_1, ZONE_2]")
    void testDepotScenario3_depot1ToZoneAToZoneB() throws Exception {
        DeliveryPlan plan = new DeliveryPlan(depot1, truck1, "Depot 1 -> Zone A -> Zone B", 14.5, 22.0, "Depot 1 to Zone A & B");
        plan.setApprovalStatus(PlanApprovalStatus.APPROVED);
        plan = deliveryPlanRepository.save(plan);
        deliveryStopRepository.save(new DeliveryStop(plan, 1, zoneA, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(1), "Stop A"));
        deliveryStopRepository.save(new DeliveryStop(plan, 2, zoneB, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(2), "Stop B"));

        DeliveryMission mission = new DeliveryMission(plan, "Mission D1-ZA-ZB");
        mission.dispatch();
        deliveryMissionRepository.save(mission);

        mockMvc.perform(get("/api/supply-operations/missions/active-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].startDepotNames[0]", is("Depot 1")))
                .andExpect(jsonPath("$[0].waypoints", hasSize(3)))
                .andExpect(jsonPath("$[0].waypoints[0]", is("DEPOT_1")))
                .andExpect(jsonPath("$[0].waypoints[1]", is("ZONE_1")))
                .andExpect(jsonPath("$[0].waypoints[2]", is("ZONE_2")))
                .andExpect(jsonPath("$[0].totalDistanceKm", is(14.5)))
                .andExpect(jsonPath("$[0].totalTravelTimeMinutes", is(22.0)));
    }

    @Test
    @DisplayName("Depot Scenario 4: Depot 2 -> Zone D -> Zone B produces multi-stop canonical waypoints [DEPOT_2, ZONE_4, ZONE_2]")
    void testDepotScenario4_depot2ToZoneDToZoneB() throws Exception {
        DeliveryPlan plan = new DeliveryPlan(depot2, truck2, "Depot 2 -> Zone D -> Zone B", 16.0, 26.0, "Depot 2 to Zone D & B");
        plan.setApprovalStatus(PlanApprovalStatus.APPROVED);
        plan = deliveryPlanRepository.save(plan);
        deliveryStopRepository.save(new DeliveryStop(plan, 1, zoneD, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(1), "Stop D"));
        deliveryStopRepository.save(new DeliveryStop(plan, 2, zoneB, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(2), "Stop B"));

        DeliveryMission mission = new DeliveryMission(plan, "Mission D2-ZD-ZB");
        mission.dispatch();
        deliveryMissionRepository.save(mission);

        mockMvc.perform(get("/api/supply-operations/missions/active-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].startDepotNames[0]", is("Depot 2")))
                .andExpect(jsonPath("$[0].waypoints", hasSize(3)))
                .andExpect(jsonPath("$[0].waypoints[0]", is("DEPOT_2")))
                .andExpect(jsonPath("$[0].waypoints[1]", is("ZONE_4")))
                .andExpect(jsonPath("$[0].waypoints[2]", is("ZONE_2")))
                .andExpect(jsonPath("$[0].totalDistanceKm", is(16.0)))
                .andExpect(jsonPath("$[0].totalTravelTimeMinutes", is(26.0)));
    }

    // =========================================================================
    // SCENARIO 6: Both rescue and supply endpoints respond correctly when active
    // =========================================================================
    @Test
    @DisplayName("Scenario 6: Both rescue operations map and supply active missions endpoints function simultaneously")
    void testScenario6_bothRescueAndSupplyActive() throws Exception {
        DeliveryPlan plan = new DeliveryPlan(depot1, truck1, "Depot 1 -> Zone B", 20.0, 30.0, "Supply Run");
        plan.setApprovalStatus(PlanApprovalStatus.APPROVED);
        plan = deliveryPlanRepository.save(plan);
        deliveryStopRepository.save(new DeliveryStop(plan, 1, zoneB, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(1), "Stop B"));

        DeliveryMission mission = new DeliveryMission(plan, "Supply Mission");
        mission.dispatch();
        deliveryMissionRepository.save(mission);

        mockMvc.perform(get("/api/supply-operations/missions/active-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].deliveryStatus", is("DISPATCHED")));

        mockMvc.perform(get("/api/rescue-operations/map/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes", not(empty())))
                .andExpect(jsonPath("$.edges", not(empty())));
    }

    // =========================================================================
    // SCENARIO 7: Delivery status lifecycle - DELIVERED and CANCELLED disappear
    // =========================================================================
    @Test
    @DisplayName("Scenario 7: Completed (DELIVERED) and CANCELLED missions are removed from active map but remain in history")
    void testScenario7_completedAndCancelledMissionsDisappearFromActiveMap() throws Exception {
        DeliveryPlan planDelivered = new DeliveryPlan(depot1, truck1, "Depot 1 -> Zone A", 10.0, 15.0, "Delivered Plan");
        planDelivered.setApprovalStatus(PlanApprovalStatus.APPROVED);
        planDelivered = deliveryPlanRepository.save(planDelivered);
        deliveryStopRepository.save(new DeliveryStop(planDelivered, 1, zoneA, DeliveryStopStatus.DELIVERED, LocalDateTime.now(), "Delivered Stop"));

        DeliveryMission missionDelivered = new DeliveryMission(planDelivered, "Delivered Mission");
        missionDelivered.dispatch();
        missionDelivered.complete();
        deliveryMissionRepository.save(missionDelivered);

        DeliveryPlan planCancelled = new DeliveryPlan(depot2, truck2, "Depot 2 -> Zone D", 10.0, 15.0, "Cancelled Plan");
        planCancelled.setApprovalStatus(PlanApprovalStatus.APPROVED);
        planCancelled = deliveryPlanRepository.save(planCancelled);
        deliveryStopRepository.save(new DeliveryStop(planCancelled, 1, zoneD, DeliveryStopStatus.PENDING, LocalDateTime.now(), "Cancelled Stop"));

        DeliveryMission missionCancelled = new DeliveryMission(planCancelled, "Cancelled Mission");
        missionCancelled.dispatch();
        missionCancelled.cancel("Severe road wash out");
        deliveryMissionRepository.save(missionCancelled);

        // Active map endpoint MUST return 0 active missions
        mockMvc.perform(get("/api/supply-operations/missions/active-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // But general mission history MUST retain both records!
        mockMvc.perform(get("/api/supply-operations/missions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    // =========================================================================
    // SCENARIO 8: Multi-depot sourcing start points
    // =========================================================================
    @Test
    @DisplayName("Scenario 8: Multi-depot sourcing includes all involved depots in route and waypoints")
    void testScenario8_multiDepotSourcing_startPoints() throws Exception {
        DeliveryPlan plan = new DeliveryPlan(depot1, truck1, "Multi-Depot Sourcing Plan", 35.0, 50.0, "Multi depot");
        plan.setApprovalStatus(PlanApprovalStatus.APPROVED);
        plan = deliveryPlanRepository.save(plan);

        // Sourced from Depot 1 and Depot 2
        PlanDepotAllocation pda1 = new PlanDepotAllocation(plan, depot1, SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        pda1.setReserved(true);
        planDepotAllocationRepository.save(pda1);

        PlanDepotAllocation pda2 = new PlanDepotAllocation(plan, depot2, SupplyItemType.POTABLE_WATER, 200.0, "litres");
        pda2.setReserved(true);
        planDepotAllocationRepository.save(pda2);

        DeliveryStop stop1 = deliveryStopRepository.save(new DeliveryStop(plan, 1, zoneB, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(1), "Stop"));

        DeliveryMission mission = new DeliveryMission(plan, "Multi-depot mission");
        mission.dispatch();
        deliveryMissionRepository.save(mission);

        mockMvc.perform(get("/api/supply-operations/missions/active-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].startDepotNames", hasItems("Depot 1", "Depot 2")))
                .andExpect(jsonPath("$[0].startDepotNodeKeys", hasItems("DEPOT_1", "DEPOT_2")))
                .andExpect(jsonPath("$[0].waypoints", hasItem("DEPOT_1")))
                .andExpect(jsonPath("$[0].waypoints", hasItem("DEPOT_2")));
    }

    // =========================================================================
    // SCENARIO 9: Vehicle info and allocated quantities inspection
    // =========================================================================
    @Test
    @DisplayName("Scenario 9: Detailed vehicle info and allocated quantities breakdown in map DTO")
    void testScenario9_vehicleInfoAndAllocations_inMapDTO() throws Exception {
        FoodRequest reqFood = new FoodRequest(60, 4, "Standard");
        reqFood.setContactName("Family 1");
        reqFood.setContactPhone("8888888888");
        reqFood.setDescription("Zone A");
        reqFood.setPeopleAffected(4);
        reqFood.setSeverity(Severity.HIGH);
        reqFood.setZone(zoneA);
        reqFood = emergencyRequestRepository.save(reqFood);

        DeliveryPlan plan = new DeliveryPlan(depot1, truck1, "Depot 1 -> Zone A", 12.0, 18.0, "Inspection Plan");
        plan.setApprovalStatus(PlanApprovalStatus.APPROVED);
        plan = deliveryPlanRepository.save(plan);

        DeliveryStop stop = deliveryStopRepository.save(new DeliveryStop(plan, 1, zoneA, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(1), "Delivery Stop A"));
        deliveryStopAllocationRepository.save(new DeliveryStopAllocation(stop, reqFood.getRequestId(), SupplyItemType.FOOD_RATIONS, 60.0, 60.0, "packets", "Rations"));

        DeliveryMission mission = new DeliveryMission(plan, "Inspection Mission");
        mission.dispatch();
        deliveryMissionRepository.save(mission);

        mockMvc.perform(get("/api/supply-operations/missions/active-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].assignedVehicleRegistration", is("TRUCK-MAP-01")))
                .andExpect(jsonPath("$[0].assignedVehicleName", is("Heavy Cargo Truck Alpha")))
                .andExpect(jsonPath("$[0].assignedVehicleType", is("HEAVY_CARGO_TRUCK")))
                .andExpect(jsonPath("$[0].stops[0].foodAllocated", is(60.0)))
                .andExpect(jsonPath("$[0].stops[0].allocations[0].supplyItemType", is("FOOD_RATIONS")))
                .andExpect(jsonPath("$[0].stops[0].allocations[0].allocatedQuantity", is(60.0)));
    }

    // =========================================================================
    // SCENARIO 10: Dynamic road network blockage alters land road routing
    // =========================================================================
    @Test
    @DisplayName("Scenario 10: Simulated land road network blockage routes around blocked corridor")
    void testScenario10_roadNetworkBlockage_influencesWaypoints() throws Exception {
        roadNetworkService.blockRoad("Zone A", "Zone B", "Flood inundation");
        assertTrue(roadNetworkService.isEdgeBlocked("Zone A", "Zone B"));

        DeliveryPlan plan = new DeliveryPlan(depot1, truck1, "Depot 1 -> Zone A -> Zone B", 35.0, 50.0, "Detour Plan");
        plan.setApprovalStatus(PlanApprovalStatus.APPROVED);
        plan = deliveryPlanRepository.save(plan);

        deliveryStopRepository.save(new DeliveryStop(plan, 1, zoneA, DeliveryStopStatus.DELIVERED, LocalDateTime.now(), "Stop 1"));
        deliveryStopRepository.save(new DeliveryStop(plan, 2, zoneB, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(1), "Stop 2"));

        DeliveryMission mission = new DeliveryMission(plan, "Detour Mission");
        mission.dispatch();
        deliveryMissionRepository.save(mission);

        mockMvc.perform(get("/api/supply-operations/missions/active-map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].waypoints", not(empty())))
                // Because Zone A <-> Zone B is blocked, shortest path goes via Zone C!
                .andExpect(jsonPath("$[0].waypoints", hasItem("ZONE_3")));
    }
}

package com.floodrescue.supply.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.dto.AddStockRequestDTO;
import com.floodrescue.supply.dto.AssignVehicleRequestDTO;
import com.floodrescue.supply.dto.CancelMissionRequestDTO;
import com.floodrescue.supply.dto.CreateDeliveryPlanRequestDTO;
import com.floodrescue.supply.dto.CreateDepotRequestDTO;
import com.floodrescue.supply.dto.DeliveryPlanResponseDTO;
import com.floodrescue.supply.dto.DispatchMissionRequestDTO;
import com.floodrescue.supply.dto.ManualDeliveryStopDTO;
import com.floodrescue.supply.dto.ManualStopAllocationDTO;
import com.floodrescue.supply.dto.PlanApprovalRequestDTO;
import com.floodrescue.supply.dto.PlanRejectionRequestDTO;
import com.floodrescue.supply.dto.RecordDeliveryRequestDTO;
import com.floodrescue.supply.dto.RegisterVehicleRequestDTO;
import com.floodrescue.supply.dto.RejectAndCreatePlanRequestDTO;
import com.floodrescue.supply.dto.RoadBlockRequestDTO;
import com.floodrescue.supply.dto.StartMissionRequestDTO;
import com.floodrescue.supply.dto.StopActionRequestDTO;
import com.floodrescue.supply.service.DeliveryPlanningService;
import com.floodrescue.supply.service.RoadNetworkService;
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
import com.floodrescue.supply.service.DepotInventoryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Person 3: SupplyOperationsController REST API Tests")
class SupplyOperationsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DepotInventoryService depotInventoryService;

    @Autowired
    private DeliveryPlanningService deliveryPlanningService;

    @Autowired
    private DeliveryAuditLogRepository deliveryAuditLogRepository;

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
    private RoadNetworkService roadNetworkService;

    private Zone zoneA;
    private Zone zoneB;
    private Depot depot;

    @BeforeEach
    void setUp() {
        roadNetworkService.resetRoadNetwork();
        cleanup();

        zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));
        zoneB = zoneRepository.findByZoneName("Zone B")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone B", "MEDIUM", 45000, 1.2)));

        depot = new Depot("North Supply Hub", "1 Depot Way", zoneA, true);
        depot = depotRepository.save(depot);
    }

    @AfterEach
    void tearDown() {
        cleanup();
    }

    private void cleanup() {
        deliveryPlanRepository.findAll().forEach(p -> {
            p.setAssignedVehicle(null);
            deliveryPlanRepository.save(p);
        });

        deliveryAuditLogRepository.deleteAll();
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
                .filter(r -> "API_TEST".equals(r.getCorrelationId()))
                .forEach(emergencyRequestRepository::delete);
    }

    private MedicalRequest createMedicalRequest(Zone zone, int kits, RequestStatus status, Severity severity) {
        MedicalRequest req = new MedicalRequest(0, 0, kits, "Emergency Trauma Kits");
        req.setZone(zone);
        req.setStatus(status);
        req.setSeverity(severity);
        req.setCorrelationId("API_TEST");
        return emergencyRequestRepository.save(req);
    }

    private FoodRequest createFoodRequest(Zone zone, int packets, RequestStatus status, Severity severity) {
        FoodRequest req = new FoodRequest(packets, 6, "Standard Rations");
        req.setZone(zone);
        req.setStatus(status);
        req.setSeverity(severity);
        req.setCorrelationId("API_TEST");
        return emergencyRequestRepository.save(req);
    }

    private WaterRequest createWaterRequest(Zone zone, double litres, RequestStatus status, Severity severity) {
        WaterRequest req = new WaterRequest(litres);
        req.setZone(zone);
        req.setStatus(status);
        req.setSeverity(severity);
        req.setCorrelationId("API_TEST");
        return emergencyRequestRepository.save(req);
    }

    @Test
    @DisplayName("GET /api/supply-operations/requests/eligible: returns eligible requests list")
    void testGetEligibleRequests() throws Exception {
        FoodRequest food = createFoodRequest(zoneA, 80, RequestStatus.QUEUED, Severity.HIGH);
        WaterRequest water = createWaterRequest(zoneA, 150.0, RequestStatus.QUEUED, Severity.MEDIUM);

        mockMvc.perform(get("/api/supply-operations/requests/eligible"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))))
                .andExpect(jsonPath("$[*].requestId", hasItems(food.getRequestId().intValue(), water.getRequestId().intValue())));
    }

    @Test
    @DisplayName("GET /api/supply-operations/requests/eligible/{id}: returns single request")
    void testGetEligibleRequestById() throws Exception {
        FoodRequest food = createFoodRequest(zoneA, 90, RequestStatus.QUEUED, Severity.HIGH);

        mockMvc.perform(get("/api/supply-operations/requests/eligible/" + food.getRequestId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value(food.getRequestId()))
                .andExpect(jsonPath("$.supplyItemType").value("FOOD_RATIONS"))
                .andExpect(jsonPath("$.remainingDemand").value(90.0));
    }

    @Test
    @DisplayName("GET /api/supply-operations/requests/{id}/stock-preview: returns sourcing estimation")
    void testPreviewStockForRequest() throws Exception {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest food = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);

        mockMvc.perform(get("/api/supply-operations/requests/" + food.getRequestId() + "/stock-preview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.supplyItemType").value("FOOD_RATIONS"))
                .andExpect(jsonPath("$.requestedQuantity").value(100.0))
                .andExpect(jsonPath("$.totalAllocatedQuantity").value(100.0))
                .andExpect(jsonPath("$.fullySourced").value(true));
    }

    @Test
    @DisplayName("POST /api/supply-operations/plans: creates draft multi-zone delivery plan")
    void testCreateDeliveryPlan() throws Exception {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 300.0, "packets");
        FoodRequest food = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);

        CreateDeliveryPlanRequestDTO request = new CreateDeliveryPlanRequestDTO(
                List.of(food.getRequestId()), "Morning distribution run");

        mockMvc.perform(post("/api/supply-operations/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.planId").exists())
                .andExpect(jsonPath("$.approvalStatus").value("DRAFT"))
                .andExpect(jsonPath("$.totalPlannedStops").value(1))
                .andExpect(jsonPath("$.stops", hasSize(1)))
                .andExpect(jsonPath("$.stops[0].allocations", hasSize(1)));
    }

    @Test
    @DisplayName("POST /api/supply-operations/plans/{id}/validate: returns validation outcome")
    void testValidatePlanEndpoint() throws Exception {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest food = createFoodRequest(zoneA, 50, RequestStatus.QUEUED, Severity.HIGH);

        CreateDeliveryPlanRequestDTO request = new CreateDeliveryPlanRequestDTO(
                List.of(food.getRequestId()), "Validation test");

        String response = mockMvc.perform(post("/api/supply-operations/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long planId = objectMapper.readTree(response).get("planId").asLong();

        mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.errors", empty()));
    }

    @Test
    @DisplayName("POST /api/supply-operations/plans/{id}/approve: approves plan and reserves stock")
    void testApprovePlanEndpoint() throws Exception {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest food = createFoodRequest(zoneA, 60, RequestStatus.QUEUED, Severity.HIGH);

        CreateDeliveryPlanRequestDTO request = new CreateDeliveryPlanRequestDTO(
                List.of(food.getRequestId()), "To Approve");

        String response = mockMvc.perform(post("/api/supply-operations/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long planId = objectMapper.readTree(response).get("planId").asLong();

        PlanApprovalRequestDTO approval = new PlanApprovalRequestDTO("CHIEF_OPERATOR");

        mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approval)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvalStatus").value("APPROVED"))
                .andExpect(jsonPath("$.approvedBy").value("CHIEF_OPERATOR"));

        // Verify canonical request remains QUEUED per Person 1 lifecycle safety
        com.floodrescue.model.EmergencyRequest reqInDb = emergencyRequestRepository.findById(food.getRequestId()).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(RequestStatus.QUEUED, reqInDb.getStatus());
    }

    @Test
    @DisplayName("POST /api/supply-operations/plans/{id}/expire: expires approved plan and releases stock")
    void testExpirePlanEndpoint() throws Exception {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest food = createFoodRequest(zoneA, 60, RequestStatus.QUEUED, Severity.HIGH);

        CreateDeliveryPlanRequestDTO request = new CreateDeliveryPlanRequestDTO(
                List.of(food.getRequestId()), "To Expire");

        String response = mockMvc.perform(post("/api/supply-operations/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long planId = objectMapper.readTree(response).get("planId").asLong();

        // First approve to reserve stock
        mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlanApprovalRequestDTO("CHIEF_OPERATOR"))))
                .andExpect(status().isOk());

        // Now expire
        PlanRejectionRequestDTO expireReq = new PlanRejectionRequestDTO("Cancelled due to flash flood", "LOGISTICS_HEAD");

        mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/expire")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(expireReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvalStatus").value("EXPIRED"));
    }

    @Test
    @DisplayName("POST /api/supply-operations/plans/{id}/reject: rejects plan")
    void testRejectPlanEndpoint() throws Exception {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest food = createFoodRequest(zoneA, 40, RequestStatus.QUEUED, Severity.LOW);

        CreateDeliveryPlanRequestDTO request = new CreateDeliveryPlanRequestDTO(
                List.of(food.getRequestId()), "To Reject");

        String response = mockMvc.perform(post("/api/supply-operations/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long planId = objectMapper.readTree(response).get("planId").asLong();

        PlanRejectionRequestDTO rejection = new PlanRejectionRequestDTO("Road flooded", "OFFICER_SARAH");

        mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rejection)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvalStatus").value("REJECTED"));
    }

    // =========================================================================
    // PHASE 5 CONTROLLER TESTS: FLEET, ROAD NETWORK, AND VEHICLE ASSIGNMENT
    // =========================================================================

    @Test
    @DisplayName("POST /api/supply-operations/vehicles: registers vehicle")
    void testRegisterVehicleEndpoint() throws Exception {
        RegisterVehicleRequestDTO request = new RegisterVehicleRequestDTO(
                "API-REG-01", VehicleType.MEDIUM_TRUCK, 3500.0, 12.0, "API Test Truck");

        mockMvc.perform(post("/api/supply-operations/vehicles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.vehicleId").exists())
                .andExpect(jsonPath("$.registrationNumber").value("API-REG-01"))
                .andExpect(jsonPath("$.vehicleType").value("MEDIUM_TRUCK"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    @DisplayName("GET /api/supply-operations/vehicles/available: returns available vehicles")
    void testGetAvailableVehiclesEndpoint() throws Exception {
        deliveryVehicleRepository.save(new DeliveryVehicle("AVAIL-01", VehicleType.LIGHT_VAN, 1000.0, 4.0, true, true, "Avail"));
        deliveryVehicleRepository.save(new DeliveryVehicle("UNAVAIL-02", VehicleType.LIGHT_VAN, 1000.0, 4.0, false, true, "Unavail"));

        mockMvc.perform(get("/api/supply-operations/vehicles/available"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[*].registrationNumber", hasItem("AVAIL-01")))
                .andExpect(jsonPath("$[*].registrationNumber", not(hasItem("UNAVAIL-02"))));
    }

    @Test
    @DisplayName("GET /api/supply-operations/road-network: returns topology and simulation disclaimer")
    void testGetRoadNetworkEndpoint() throws Exception {
        mockMvc.perform(get("/api/supply-operations/road-network"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes", hasItems("Zone A", "Zone B", "Zone C", "Zone D")))
                .andExpect(jsonPath("$.simulationDisclaimer", containsString("DEMO SIMULATION")));
    }

    @Test
    @DisplayName("POST /api/supply-operations/road-network/block & unblock: dynamic road blockage")
    void testBlockAndUnblockRoadEndpoint() throws Exception {
        RoadBlockRequestDTO blockReq = new RoadBlockRequestDTO("Zone A", "Zone B", true, "Mudslide on Highway 1");

        mockMvc.perform(post("/api/supply-operations/road-network/block")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blockReq)))
                .andExpect(status().isOk());

        assertTrue(roadNetworkService.isEdgeBlocked("Zone A", "Zone B"));

        mockMvc.perform(post("/api/supply-operations/road-network/unblock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blockReq)))
                .andExpect(status().isOk());

        assertFalse(roadNetworkService.isEdgeBlocked("Zone A", "Zone B"));
    }

    @Test
    @DisplayName("POST /api/supply-operations/plans/{id}/assign-vehicle & release-vehicle: lifecycle flow")
    void testAssignAndReleaseVehicleEndpoint() throws Exception {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest food = createFoodRequest(zoneA, 60, RequestStatus.QUEUED, Severity.HIGH);

        // 1. Create and approve plan
        CreateDeliveryPlanRequestDTO request = new CreateDeliveryPlanRequestDTO(
                List.of(food.getRequestId()), "Assignment API Test");

        String planJson = mockMvc.perform(post("/api/supply-operations/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long planId = objectMapper.readTree(planJson).get("planId").asLong();

        mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlanApprovalRequestDTO("CHIEF_OPERATOR"))))
                .andExpect(status().isOk());

        // 2. Register vehicle
        DeliveryVehicle vehicle = deliveryVehicleRepository.save(
                new DeliveryVehicle("API-ASSIGN-TRK", VehicleType.MEDIUM_TRUCK, 3000.0, 10.0, true, true, "Truck"));

        // 3. Preview suitability
        mockMvc.perform(get("/api/supply-operations/plans/" + planId + "/cargo-suitability/" + vehicle.getVehicleId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suitable").value(true))
                .andExpect(jsonPath("$.weightFit").value(true));

        // 4. Preview route
        mockMvc.perform(get("/api/supply-operations/plans/" + planId + "/route-preview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reachable").value(true))
                .andExpect(jsonPath("$.demoSimulationNotice", containsString("DEMO SIMULATION")));

        // 5. Assign vehicle
        AssignVehicleRequestDTO assignReq = new AssignVehicleRequestDTO(
                vehicle.getVehicleId(), "LOGISTICS_CAPTAIN", "Ready for staging");

        mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/assign-vehicle")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedVehicleId").value(vehicle.getVehicleId().intValue()))
                .andExpect(jsonPath("$.assignedVehicleRegistration").value("API-ASSIGN-TRK"));

        // Verify vehicle is now unavailable
        DeliveryVehicle vehicleInDb = deliveryVehicleRepository.findById(vehicle.getVehicleId()).orElseThrow();
        assertFalse(vehicleInDb.isAvailable());

        // 6. Release vehicle
        mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/release-vehicle")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlanRejectionRequestDTO("Cancelled assignment", "LOGISTICS_CAPTAIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedVehicleId").doesNotExist());

        // Verify vehicle is available again
        DeliveryVehicle vehicleRestored = deliveryVehicleRepository.findById(vehicle.getVehicleId()).orElseThrow();
        assertTrue(vehicleRestored.isAvailable());
    }

    @Test
    @DisplayName("Phase 6 Endpoints: Dispatch, execute, deliver, and complete mission flow")
    void testDispatchMissionAndExecutionLifecycleEndpoints() throws Exception {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest food = createFoodRequest(zoneA, 80, RequestStatus.QUEUED, Severity.HIGH);

        // 1. Create and approve plan
        CreateDeliveryPlanRequestDTO planReq = new CreateDeliveryPlanRequestDTO(
                List.of(food.getRequestId()), "Dispatch Flow Test");

        String planJson = mockMvc.perform(post("/api/supply-operations/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(planReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long planId = objectMapper.readTree(planJson).get("planId").asLong();

        mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlanApprovalRequestDTO("APPROVER_1"))))
                .andExpect(status().isOk());

        // 2. Assign vehicle
        DeliveryVehicle vehicle = deliveryVehicleRepository.save(
                new DeliveryVehicle("API-DISP-TRK", VehicleType.MEDIUM_TRUCK, 3000.0, 10.0, true, true, "Truck"));

        mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/assign-vehicle")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignVehicleRequestDTO(vehicle.getVehicleId(), "DISPATCHER"))))
                .andExpect(status().isOk());

        // 3. Dispatch plan
        String missionJson = mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/dispatch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new DispatchMissionRequestDTO("DISPATCHER", "Proceed immediately"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.deliveryStatus").value("DISPATCHED"))
                .andExpect(jsonPath("$.planId").value(planId.intValue()))
                .andReturn().getResponse().getContentAsString();

        Long missionId = objectMapper.readTree(missionJson).get("missionId").asLong();

        // 4. Query mission
        mockMvc.perform(get("/api/supply-operations/missions/" + missionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.missionId").value(missionId.intValue()));

        // Query by plan
        mockMvc.perform(get("/api/supply-operations/missions/plan/" + planId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.missionId").value(missionId.intValue()));

        // 5. Start mission
        mockMvc.perform(post("/api/supply-operations/missions/" + missionId + "/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StartMissionRequestDTO("DRIVER_1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveryStatus").value("IN_TRANSIT"));

        // 6. View stops
        String stopsJson = mockMvc.perform(get("/api/supply-operations/missions/" + missionId + "/stops"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andReturn().getResponse().getContentAsString();

        Long stopId = objectMapper.readTree(stopsJson).get(0).get("stopId").asLong();

        // 7. Mark stop arrived
        mockMvc.perform(post("/api/supply-operations/missions/" + missionId + "/stops/" + stopId + "/arrive")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StopActionRequestDTO("DRIVER_1", "Arrived at zone"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARRIVED"));

        // 8. Record delivery
        RecordDeliveryRequestDTO recordReq = new RecordDeliveryRequestDTO(
                food.getRequestId(), SupplyItemType.FOOD_RATIONS, 80.0, "DRIVER_1", "Direct drop to community leader");

        mockMvc.perform(post("/api/supply-operations/missions/" + missionId + "/stops/" + stopId + "/deliveries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(recordReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.actualDeliveredQuantity").value(80.0))
                .andExpect(jsonPath("$.fullyDelivered").value(true));

        // 9. View delivery records
        mockMvc.perform(get("/api/supply-operations/missions/" + missionId + "/stops/" + stopId + "/deliveries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/supply-operations/missions/" + missionId + "/deliveries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // 10. Mark stop delivered
        mockMvc.perform(post("/api/supply-operations/missions/" + missionId + "/stops/" + stopId + "/mark-delivered")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StopActionRequestDTO("DRIVER_1", "Drop verified"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"));

        // 11. Complete mission
        mockMvc.perform(post("/api/supply-operations/missions/" + missionId + "/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StopActionRequestDTO("CHIEF_OFFICER", "All stops done"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveryStatus").value("DELIVERED"));
    }

    @Test
    @DisplayName("Phase 6 Endpoints: Mark stop failed and cancel mission flow")
    void testMissionStopFailedAndCancelEndpoints() throws Exception {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        FoodRequest food = createFoodRequest(zoneA, 50, RequestStatus.QUEUED, Severity.HIGH);

        CreateDeliveryPlanRequestDTO planReq = new CreateDeliveryPlanRequestDTO(
                List.of(food.getRequestId()), "Cancel Flow Test");

        String planJson = mockMvc.perform(post("/api/supply-operations/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(planReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long planId = objectMapper.readTree(planJson).get("planId").asLong();

        mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlanApprovalRequestDTO("APPROVER_2"))))
                .andExpect(status().isOk());

        DeliveryVehicle vehicle = deliveryVehicleRepository.save(
                new DeliveryVehicle("API-CANCEL-TRK", VehicleType.LIGHT_VAN, 1500.0, 5.0, true, true, "Van"));

        mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/assign-vehicle")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AssignVehicleRequestDTO(vehicle.getVehicleId(), "DISPATCHER"))))
                .andExpect(status().isOk());

        String missionJson = mockMvc.perform(post("/api/supply-operations/plans/" + planId + "/dispatch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new DispatchMissionRequestDTO("DISPATCHER", "Depart"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long missionId = objectMapper.readTree(missionJson).get("missionId").asLong();

        // Cancel mission
        mockMvc.perform(post("/api/supply-operations/missions/" + missionId + "/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CancelMissionRequestDTO("Flash flood warning", "COMMANDER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveryStatus").value("CANCELLED"));
    }

    @Test
    @DisplayName("GET /api/supply-operations/depots lists active depots with inventory")
    void testGetAllDepots() throws Exception {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.POTABLE_WATER, 1000.0, "litres");

        mockMvc.perform(get("/api/supply-operations/depots"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].depotName").value("North Supply Hub"))
                .andExpect(jsonPath("$[0].inventories", hasSize(greaterThanOrEqualTo(2))));
    }

    @Test
    @DisplayName("GET /api/supply-operations/depots/{depotId}/inventory returns depot inventory")
    void testGetDepotInventory() throws Exception {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.MEDICAL_KIT, 75.0, "kits");

        mockMvc.perform(get("/api/supply-operations/depots/" + depot.getDepotId() + "/inventory"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].supplyItemType").value("MEDICAL_KIT"))
                .andExpect(jsonPath("$[0].availableQuantity").value(75.0))
                .andExpect(jsonPath("$[0].reservedQuantity").value(0.0))
                .andExpect(jsonPath("$[0].totalQuantity").value(75.0));
    }

    @Test
    @DisplayName("GET /api/supply-operations/depots/{depotId}/inventory returns 404 for nonexistent depot")
    void testGetDepotInventoryNonexistent() throws Exception {
        mockMvc.perform(get("/api/supply-operations/depots/999999/inventory"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/supply-operations/depots/{depotId}/inventory returns 400 for invalid ID")
    void testGetDepotInventoryInvalidId() throws Exception {
        mockMvc.perform(get("/api/supply-operations/depots/-1/inventory"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/supply-operations/depots/{depotId}/stock adds stock successfully")
    void testAddStockSuccess() throws Exception {
        AddStockRequestDTO request = new AddStockRequestDTO(SupplyItemType.FOOD_RATIONS, 250.0, "packets");

        mockMvc.perform(post("/api/supply-operations/depots/" + depot.getDepotId() + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.supplyItemType").value("FOOD_RATIONS"))
                .andExpect(jsonPath("$.availableQuantity").value(250.0))
                .andExpect(jsonPath("$.totalQuantity").value(250.0))
                .andExpect(jsonPath("$.unit").value("packets"));

        // Add additional stock to existing item
        AddStockRequestDTO restock = new AddStockRequestDTO(SupplyItemType.FOOD_RATIONS, 150.0, "packets");
        mockMvc.perform(post("/api/supply-operations/depots/" + depot.getDepotId() + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(restock)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.availableQuantity").value(400.0))
                .andExpect(jsonPath("$.totalQuantity").value(400.0));
    }

    @Test
    @DisplayName("POST /api/supply-operations/depots/{depotId}/stock validates inputs")
    void testAddStockValidation() throws Exception {
        // Missing body
        mockMvc.perform(post("/api/supply-operations/depots/" + depot.getDepotId() + "/stock")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());

        // Missing supply item type
        AddStockRequestDTO noType = new AddStockRequestDTO(null, 100.0, "units");
        mockMvc.perform(post("/api/supply-operations/depots/" + depot.getDepotId() + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(noType)))
                .andExpect(status().isBadRequest());

        // Zero quantity
        AddStockRequestDTO zeroQty = new AddStockRequestDTO(SupplyItemType.FOOD_RATIONS, 0.0, "units");
        mockMvc.perform(post("/api/supply-operations/depots/" + depot.getDepotId() + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(zeroQty)))
                .andExpect(status().isBadRequest());

        // Negative quantity
        AddStockRequestDTO negQty = new AddStockRequestDTO(SupplyItemType.FOOD_RATIONS, -50.0, "units");
        mockMvc.perform(post("/api/supply-operations/depots/" + depot.getDepotId() + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(negQty)))
                .andExpect(status().isBadRequest());

        // Nonexistent depot
        AddStockRequestDTO validReq = new AddStockRequestDTO(SupplyItemType.FOOD_RATIONS, 50.0, "units");
        mockMvc.perform(post("/api/supply-operations/depots/999999/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /api/supply-operations/depots creates a new depot and GET /depots/{id} returns it")
    void testCreateDepotAndGetById() throws Exception {
        CreateDepotRequestDTO request = new CreateDepotRequestDTO(
                "Controller Test Depot",
                "123 Logistics Park",
                zoneA.getZoneId(),
                true
        );

        String json = mockMvc.perform(post("/api/supply-operations/depots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.depotName").value("Controller Test Depot"))
                .andExpect(jsonPath("$.zoneId").value(zoneA.getZoneId()))
                .andExpect(jsonPath("$.zoneName").value("Zone A"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();

        Long createdId = objectMapper.readTree(json).get("depotId").asLong();

        // Retrieve by ID
        mockMvc.perform(get("/api/supply-operations/depots/" + createdId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.depotId").value(createdId))
                .andExpect(jsonPath("$.depotName").value("Controller Test Depot"))
                .andExpect(jsonPath("$.zoneName").value("Zone A"));

        // Retrieve non-existent ID
        mockMvc.perform(get("/api/supply-operations/depots/999999"))
                .andExpect(status().isNotFound());

        // Duplicate name returns 400
        mockMvc.perform(post("/api/supply-operations/depots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /plans/{planId}/reject-and-create creates replacement plan with 10 medical kits and 100 food rations at Depot 1")
    void testRejectAndCreatePlanSuccessWithMedicalKitsAndFoodRations() throws Exception {
        // Stock: Depot 1 has 150 medical kits and 500 food packets
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.MEDICAL_KIT, 150.0, "kits");
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");

        // Fleet: 1 truck available with ample capacity
        deliveryVehicleRepository.save(new DeliveryVehicle("TRK-TEST", VehicleType.MEDIUM_TRUCK, 2500.0, 10.0, true, true, "Standard Truck"));

        // Demands: Stop 1 = Request #12 (MedicalRequest, 10 kits), Stop 2 = Request #13 (FoodRequest, 100 packets)
        MedicalRequest req12 = createMedicalRequest(zoneA, 10, RequestStatus.QUEUED, Severity.HIGH);
        FoodRequest req13 = createFoodRequest(zoneB, 100, RequestStatus.QUEUED, Severity.HIGH);

        // Initial draft delivery plan to reject
        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req13.getRequestId()), "Initial Draft to Reject"));
        Long oldPlanId = draft.getPlanId();

        // Exact JSON payload replicating StopRouteEditorComponent submission
        String requestJson = """
                {
                    "reason": "Replaced by manual plan to optimize route sequence",
                    "officerName": "Officer John Doe",
                    "startDepotId": %d,
                    "notes": "Manual reconfiguration via Stop Route Editor",
                    "stops": [
                        {
                            "stopSequence": 1,
                            "zoneId": %d,
                            "allocations": [
                                {
                                    "requestId": %d,
                                    "supplyItemType": "MEDICAL_KITS",
                                    "quantity": 10.0,
                                    "sourceDepotId": %d
                                }
                            ]
                        },
                        {
                            "stopSequence": 2,
                            "zoneId": %d,
                            "allocations": [
                                {
                                    "requestId": %d,
                                    "supplyItemType": "FOOD_RATIONS",
                                    "quantity": 100.0,
                                    "sourceDepotId": %d
                                }
                            ]
                        }
                    ]
                }
                """.formatted(
                depot.getDepotId(),
                zoneA.getZoneId(), req12.getRequestId(), depot.getDepotId(),
                zoneB.getZoneId(), req13.getRequestId(), depot.getDepotId()
        );

        mockMvc.perform(post("/api/supply-operations/plans/" + oldPlanId + "/reject-and-create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.approvalStatus").value("DRAFT"))
                .andExpect(jsonPath("$.stops", hasSize(2)))
                .andExpect(jsonPath("$.stops[0].zoneName").value("Zone A"))
                .andExpect(jsonPath("$.stops[0].allocations[0].supplyItemType").value("MEDICAL_KIT"))
                .andExpect(jsonPath("$.stops[0].allocations[0].allocatedQuantity").value(10.0))
                .andExpect(jsonPath("$.stops[1].zoneName").value("Zone B"))
                .andExpect(jsonPath("$.stops[1].allocations[0].supplyItemType").value("FOOD_RATIONS"))
                .andExpect(jsonPath("$.stops[1].allocations[0].allocatedQuantity").value(100.0));

        // Verify audit log exists
        var auditLogs = deliveryAuditLogRepository.findByOldPlanIdOrNewPlanId(oldPlanId, oldPlanId);
        assertFalse(auditLogs.isEmpty());
        assertEquals("REJECT_AND_REPLACE", auditLogs.get(0).getAction());
        assertEquals("Officer John Doe", auditLogs.get(0).getActor());
    }

    @Test
    @DisplayName("POST /plans/{planId}/reject-and-create proves supplyingDepotId alias reaches service with numeric ID")
    void testRejectAndCreatePlanSupplyingDepotIdAlias() throws Exception {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.MEDICAL_KIT, 50.0, "kits");
        deliveryVehicleRepository.save(new DeliveryVehicle("TRK-ALIAS", VehicleType.LIGHT_VAN, 1500.0, 5.0, true, true, "Van"));

        MedicalRequest req = createMedicalRequest(zoneA, 5, RequestStatus.QUEUED, Severity.HIGH);
        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Initial Draft"));
        Long oldPlanId = draft.getPlanId();

        // Sends supplyingDepotId and itemType (the legacy/frontend aliases)
        String requestJson = """
                {
                    "reason": "Test supplyingDepotId property mapping",
                    "officerName": "Officer Alice",
                    "startDepotId": %d,
                    "stops": [
                        {
                            "stopSequence": 1,
                            "zoneId": %d,
                            "allocations": [
                                {
                                    "requestId": %d,
                                    "itemType": "MEDICAL_KIT",
                                    "quantity": 5.0,
                                    "supplyingDepotId": %d
                                }
                            ]
                        }
                    ]
                }
                """.formatted(depot.getDepotId(), zoneA.getZoneId(), req.getRequestId(), depot.getDepotId());

        mockMvc.perform(post("/api/supply-operations/plans/" + oldPlanId + "/reject-and-create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.approvalStatus").value("DRAFT"))
                .andExpect(jsonPath("$.stops[0].allocations[0].allocatedQuantity").value(5.0));
    }

    @Test
    @DisplayName("POST /plans/{planId}/reject-and-create missing sourceDepotId is refused")
    void testRejectAndCreatePlanMissingSourceDepotIdRefused() throws Exception {
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.MEDICAL_KIT, 50.0, "kits");
        MedicalRequest req = createMedicalRequest(zoneA, 5, RequestStatus.QUEUED, Severity.HIGH);
        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req.getRequestId()), "Initial Draft"));
        Long oldPlanId = draft.getPlanId();

        // Omit sourceDepotId and supplyingDepotId
        String requestJson = """
                {
                    "reason": "Missing source depot id test",
                    "officerName": "Officer Alice",
                    "startDepotId": %d,
                    "stops": [
                        {
                            "stopSequence": 1,
                            "zoneId": %d,
                            "allocations": [
                                {
                                    "requestId": %d,
                                    "supplyItemType": "MEDICAL_KIT",
                                    "quantity": 5.0
                                }
                            ]
                        }
                    ]
                }
                """.formatted(depot.getDepotId(), zoneA.getZoneId(), req.getRequestId());

        mockMvc.perform(post("/api/supply-operations/plans/" + oldPlanId + "/reject-and-create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Allocation must specify a source Depot ID")));
    }

    @Test
    @DisplayName("POST /plans/{planId}/reject-and-create insufficient stock is refused with clear shortage message")
    void testRejectAndCreatePlanInsufficientStockRefusedWithShortage() throws Exception {
        // Depot has 150 medical kits and 50 food rations
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.MEDICAL_KIT, 150.0, "kits");
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0, "packets");
        deliveryVehicleRepository.save(new DeliveryVehicle("TRK-CAP", VehicleType.MEDIUM_TRUCK, 2500.0, 10.0, true, true, "Standard Truck"));

        // Initial draft created with 20 food rations (fits within 50 available)
        FoodRequest foodDraftReq = createFoodRequest(zoneA, 20, RequestStatus.QUEUED, Severity.HIGH);
        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodDraftReq.getRequestId()), "Initial Draft"));
        Long oldPlanId = draft.getPlanId();

        // Medical request needing 200 kits
        MedicalRequest medReq = createMedicalRequest(zoneA, 200, RequestStatus.QUEUED, Severity.HIGH);

        // Attempt manual replacement allocating 200 kits when only 150 available
        String requestJson = """
                {
                    "reason": "Testing stock shortage message",
                    "officerName": "Officer Alice",
                    "startDepotId": %d,
                    "stops": [
                        {
                            "stopSequence": 1,
                            "zoneId": %d,
                            "allocations": [
                                {
                                    "requestId": %d,
                                    "supplyItemType": "MEDICAL_KIT",
                                    "quantity": 200.0,
                                    "sourceDepotId": %d
                                }
                            ]
                        }
                    ]
                }
                """.formatted(depot.getDepotId(), zoneA.getZoneId(), medReq.getRequestId(), depot.getDepotId());

        mockMvc.perform(post("/api/supply-operations/plans/" + oldPlanId + "/reject-and-create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("Insufficient stock at North Supply Hub for MEDICAL_KIT")))
                .andExpect(jsonPath("$.message").value(containsString("Required: 200.0, Available: 150.0 (Shortage: 50.0)")));
    }
}


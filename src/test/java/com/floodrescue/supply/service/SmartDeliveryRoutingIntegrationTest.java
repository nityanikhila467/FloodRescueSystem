package com.floodrescue.supply.service;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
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
import com.floodrescue.supply.dto.CreateDeliveryPlanRequestDTO;
import com.floodrescue.supply.dto.DeliveryAuditLogResponseDTO;
import com.floodrescue.supply.dto.DeliveryPlanCandidateDTO;
import com.floodrescue.supply.dto.DeliveryPlanResponseDTO;
import com.floodrescue.supply.dto.ManualDeliveryStopDTO;
import com.floodrescue.supply.dto.ManualStopAllocationDTO;
import com.floodrescue.supply.dto.RejectAndCreatePlanRequestDTO;
import com.floodrescue.supply.repository.DeliveryAuditLogRepository;
import com.floodrescue.supply.repository.DeliveryPlanRepository;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import com.floodrescue.supply.repository.DepotInventoryRepository;
import com.floodrescue.supply.repository.DepotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests verifying smart candidate delivery routing, multi-depot sourcing,
 * split missions under vehicle capacity limits, manual plan stop editor validation,
 * and delivery audit logging.
 */
@SpringBootTest
@Transactional
public class SmartDeliveryRoutingIntegrationTest {

    @Autowired
    private DeliveryPlanningService deliveryPlanningService;

    @Autowired
    private DeliveryPlanRepository deliveryPlanRepository;

    @Autowired
    private DeliveryAuditLogRepository deliveryAuditLogRepository;

    @Autowired
    private DepotRepository depotRepository;

    @Autowired
    private DepotInventoryRepository depotInventoryRepository;

    @Autowired
    private DepotInventoryService depotInventoryService;

    @Autowired
    private DeliveryVehicleRepository deliveryVehicleRepository;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    @Autowired
    private RoadNetworkService roadNetworkService;

    private Zone zoneA;
    private Zone zoneB;
    private Zone zoneD;
    private Depot depot1;
    private Depot depot2;

    @BeforeEach
    void setUp() {
        roadNetworkService.resetRoadNetwork();

        zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12000, 2.0)));
        zoneB = zoneRepository.findByZoneName("Zone B")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone B", "MEDIUM", 45000, 1.2)));
        zoneD = zoneRepository.findByZoneName("Zone D")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone D", "CRITICAL", 18000, 3.5)));

        depotRepository.deleteAll();
        depot1 = depotRepository.save(new Depot("Depot 1", "100 North Relief Way, Zone A", zoneA, true));
        depot2 = depotRepository.save(new Depot("Depot 2", "400 Highland Logistics Blvd, Zone D", zoneD, true));

        deliveryVehicleRepository.deleteAll();
    }

    private FoodRequest createFoodRequest(Zone zone, int packets) {
        FoodRequest req = new FoodRequest(packets, 6, "Standard Relief Rations");
        req.setZone(zone);
        req.setStatus(RequestStatus.QUEUED);
        req.setSeverity(Severity.HIGH);
        req.setCorrelationId("SMART_ROUTING_TEST");
        return emergencyRequestRepository.save(req);
    }

    private MedicalRequest createMedicalRequest(Zone zone, int kits) {
        MedicalRequest req = new MedicalRequest(0, 0, kits, "Emergency Trauma Kits");
        req.setZone(zone);
        req.setStatus(RequestStatus.QUEUED);
        req.setSeverity(Severity.HIGH);
        req.setCorrelationId("SMART_ROUTING_TEST");
        return emergencyRequestRepository.save(req);
    }

    @Test
    @DisplayName("Test 1: Zone D case picks optimal route without the Depot 1 -> Depot 2 detour")
    void testZoneDCasePicksRouteWithoutDetour() {
        // Stock: Depot 1 has 500 packets (in Zone A), Depot 2 has 400 packets (in Zone D)
        depotInventoryService.addStock(depot1.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");
        depotInventoryService.addStock(depot2.getDepotId(), SupplyItemType.FOOD_RATIONS, 400.0, "packets");

        // Fleet: Only 1 vehicle available in fleet (forces single-vehicle candidate comparison)
        deliveryVehicleRepository.save(new DeliveryVehicle("TRK-01", VehicleType.MEDIUM_TRUCK, 2500.0, 10.0, true, true, "Standard Truck"));

        // Demands: Zone A (10 packets), Zone D (10 packets)
        FoodRequest reqA = createFoodRequest(zoneA, 10);
        FoodRequest reqD = createFoodRequest(zoneD, 10);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqA.getRequestId(), reqD.getRequestId()), "Zone D Detour Test"));

        assertNotNull(draft);

        // Verify Candidate B was rejected because only 1 vehicle was free
        assertNotNull(draft.getCandidateEvaluations());
        DeliveryPlanCandidateDTO candB = draft.getCandidateEvaluations().stream()
                .filter(c -> "SPLIT_MISSIONS".equals(c.getCandidateType()))
                .findFirst().orElse(null);
        if (candB != null) {
            assertFalse(candB.isFeasible(), "Candidate B must not be feasible with only 1 vehicle available");
            assertEquals("needs 2 vehicles, only 1 free", candB.getRejectionReason(),
                    "Rejection reason must explicitly state vehicle shortage");
        }

        // Selected candidate is Candidate A (Depot 1): Single depot supplies 100% demands without Depot 2 detour
        assertEquals(28.0, draft.getEstimatedTotalDistanceKm(), 0.5);
        assertTrue(draft.getEstimatedTotalDistanceKm() < 58.0, "Route must strictly avoid the 58.5 km detour");
        assertTrue(draft.getRouteSummary().contains("Depot 1 -> Zone A -> Zone D"));
        assertFalse(draft.getRouteSummary().contains("Depot 2"), "Route must not detour to Depot 2");

        // Check selection reason is recorded
        assertNotNull(draft.getSelectionReason());
        assertTrue(draft.getSelectionReason().contains("Candidate A"));
    }

    @Test
    @DisplayName("Test 2: Split into two missions when one vehicle can't serve everything")
    void testSplitIntoTwoMissionsWhenOneVehicleCannotServeEverything() {
        depotInventoryService.addStock(depot1.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");
        depotInventoryService.addStock(depot2.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");

        // Fleet: 2 vehicles available, but each has small cargo capacity (100 kg = 200 food packets)
        deliveryVehicleRepository.save(new DeliveryVehicle("VAN-01", VehicleType.LIGHT_VAN, 100.0, 2.0, true, true, "Small Van 1"));
        deliveryVehicleRepository.save(new DeliveryVehicle("VAN-02", VehicleType.LIGHT_VAN, 100.0, 2.0, true, true, "Small Van 2"));

        // Demands: Zone A needs 150 packets (75 kg), Zone D needs 150 packets (75 kg).
        // Total cargo weight = 150 kg, which exceeds single vehicle capacity (100 kg max).
        FoodRequest reqA = createFoodRequest(zoneA, 150);
        FoodRequest reqD = createFoodRequest(zoneD, 150);

        List<DeliveryPlanResponseDTO> plans = deliveryPlanningService.createDraftDeliveryPlans(
                new CreateDeliveryPlanRequestDTO(List.of(reqA.getRequestId(), reqD.getRequestId()), "Capacity Split Test"));

        // Must split into two missions because a single vehicle cannot carry all cargo
        assertEquals(2, plans.size(), "Planner must split into two missions when single vehicle capacity is exceeded");

        DeliveryPlanResponseDTO plan1 = plans.get(0);
        DeliveryPlanResponseDTO plan2 = plans.get(1);

        assertNotNull(plan1.getSplitGroupId());
        assertEquals(plan1.getSplitGroupId(), plan2.getSplitGroupId(), "Split missions must share a split group ID");

        // Mission 1 serves Zone A from Depot 1 (75 kg <= 100 kg)
        assertEquals(depot1.getDepotId(), plan1.getDepotAllocations().get(0).getDepotId());
        // Mission 2 serves Zone D from Depot 2 (75 kg <= 100 kg)
        assertEquals(depot2.getDepotId(), plan2.getDepotAllocations().get(0).getDepotId());

        // Each mission fits within single vehicle capacity
        double plan1Qty = plan1.getDepotAllocations().get(0).getAllocatedQuantity();
        double plan2Qty = plan2.getDepotAllocations().get(0).getAllocatedQuantity();
        assertEquals(150.0, plan1Qty);
        assertEquals(150.0, plan2Qty);
    }

    @Test
    @DisplayName("Test 3: Manual plan with insufficient stock is refused")
    void testManualPlanWithInsufficientStockRefused() {
        // Depot 1 has 50 food packets
        depotInventoryService.addStock(depot1.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0, "packets");

        FoodRequest reqA = createFoodRequest(zoneA, 100);
        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqA.getRequestId()), "Initial Draft"));

        // Attempt manual replan requesting 100 packets from Depot 1 (available: 50)
        RejectAndCreatePlanRequestDTO manualRequest = new RejectAndCreatePlanRequestDTO(
                "Manual plan with too high request",
                "OFFICER_BOB",
                depot1.getDepotId(),
                List.of(new ManualDeliveryStopDTO(
                        1,
                        zoneA.getZoneId(),
                        List.of(new ManualStopAllocationDTO(reqA.getRequestId(), SupplyItemType.FOOD_RATIONS, 100.0, depot1.getDepotId()))
                )),
                "Testing insufficient stock refusal"
        );

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryPlanningService.rejectAndCreatePlan(draft.getPlanId(), manualRequest)
        );

        assertTrue(ex.getMessage().contains("Insufficient stock at Depot 1 for FOOD_RATIONS"),
                "Refusal message must pinpoint the exact depot and shortage");
    }

    @Test
    @DisplayName("Test 4: Manual plan with missing reason is refused")
    void testManualPlanWithMissingReasonRefused() {
        depotInventoryService.addStock(depot1.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");

        FoodRequest reqA = createFoodRequest(zoneA, 20);
        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqA.getRequestId()), "Initial Draft"));

        // Case A: Reason is null
        RejectAndCreatePlanRequestDTO nullReasonRequest = new RejectAndCreatePlanRequestDTO(
                null,
                "OFFICER_BOB",
                depot1.getDepotId(),
                List.of(new ManualDeliveryStopDTO(
                        1,
                        zoneA.getZoneId(),
                        List.of(new ManualStopAllocationDTO(reqA.getRequestId(), SupplyItemType.FOOD_RATIONS, 20.0, depot1.getDepotId()))
                )),
                "Notes"
        );

        IllegalArgumentException ex1 = assertThrows(IllegalArgumentException.class, () ->
                deliveryPlanningService.rejectAndCreatePlan(draft.getPlanId(), nullReasonRequest)
        );
        assertTrue(ex1.getMessage().contains("Rejection and replanning reason is required"));

        // Case B: Reason is whitespace
        nullReasonRequest.setReason("   ");
        IllegalArgumentException ex2 = assertThrows(IllegalArgumentException.class, () ->
                deliveryPlanningService.rejectAndCreatePlan(draft.getPlanId(), nullReasonRequest)
        );
        assertTrue(ex2.getMessage().contains("Rejection and replanning reason is required"));
    }

    @Test
    @DisplayName("Test 5: Delivery audit entry recorded on rejection + replacement")
    void testDeliveryAuditEntryRecordedOnRejectionAndReplacement() {
        depotInventoryService.addStock(depot1.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");

        FoodRequest reqA = createFoodRequest(zoneA, 20);
        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(reqA.getRequestId()), "Initial Draft"));

        Long oldPlanId = draft.getPlanId();
        String reason = "Field officer reported road washed out; manually rerouted via high ground pass";
        String officer = "LOGISTICS_CHIEF_ALICE";

        RejectAndCreatePlanRequestDTO validManualRequest = new RejectAndCreatePlanRequestDTO(
                reason,
                officer,
                depot1.getDepotId(),
                List.of(new ManualDeliveryStopDTO(
                        1,
                        zoneA.getZoneId(),
                        List.of(new ManualStopAllocationDTO(reqA.getRequestId(), SupplyItemType.FOOD_RATIONS, 20.0, depot1.getDepotId()))
                )),
                "Manual bypass notes"
        );

        DeliveryPlanResponseDTO newPlan = deliveryPlanningService.rejectAndCreatePlan(oldPlanId, validManualRequest);

        // Old plan is transitioned to REJECTED
        DeliveryPlan oldPlanEntity = deliveryPlanRepository.findById(oldPlanId).orElseThrow();
        assertEquals(PlanApprovalStatus.REJECTED, oldPlanEntity.getApprovalStatus());

        // New plan is created in DRAFT status
        assertNotNull(newPlan.getPlanId());
        assertNotEquals(oldPlanId, newPlan.getPlanId());
        assertEquals(PlanApprovalStatus.DRAFT, newPlan.getApprovalStatus());

        // Delivery audit log contains authoritative entry with old plan, new plan, reason, actor, and timestamp
        List<DeliveryAuditLogResponseDTO> auditLogs = deliveryPlanningService.getDeliveryAuditLogs();
        assertFalse(auditLogs.isEmpty());

        DeliveryAuditLogResponseDTO entry = auditLogs.stream()
                .filter(a -> oldPlanId.equals(a.getOldPlanId()) && newPlan.getPlanId().equals(a.getNewPlanId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Audit log record not found for rejection + replacement"));

        assertEquals(oldPlanId, entry.getOldPlanId());
        assertEquals(newPlan.getPlanId(), entry.getNewPlanId());
        assertEquals("REJECT_AND_REPLACE", entry.getAction());
        assertEquals(reason, entry.getReason());
        assertEquals(officer, entry.getActor());
        assertNotNull(entry.getTimestamp());
        assertTrue(entry.getDetails().contains("rejected by officer '" + officer + "'"));
    }

    @Test
    @DisplayName("Test 6: Valid manual replacement plan with 10 medical kits and 100 food rations succeeds")
    void testValidManualPlanWithMedicalKitsAndFoodRationsSucceeds() {
        // Stock: Depot 1 has 150 medical kits and 500 food packets
        depotInventoryService.addStock(depot1.getDepotId(), SupplyItemType.MEDICAL_KIT, 150.0, "kits");
        depotInventoryService.addStock(depot1.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");

        // Fleet: 1 truck available
        deliveryVehicleRepository.save(new DeliveryVehicle("TRK-TEST", VehicleType.MEDIUM_TRUCK, 2500.0, 10.0, true, true, "Standard Truck"));

        // Demands: Stop 1 = Request #12 (MedicalRequest, 10 kits), Stop 2 = Request #13 (FoodRequest, 100 packets)
        MedicalRequest req12 = createMedicalRequest(zoneA, 10);
        FoodRequest req13 = createFoodRequest(zoneB, 100);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req13.getRequestId()), "Initial Draft to Reject"));
        Long oldPlanId = draft.getPlanId();

        RejectAndCreatePlanRequestDTO request = new RejectAndCreatePlanRequestDTO(
                "Manual plan with 10 medical kits and 100 food rations",
                "OFFICER_CAROL",
                depot1.getDepotId(),
                List.of(
                        new ManualDeliveryStopDTO(1, zoneA.getZoneId(), List.of(
                                new ManualStopAllocationDTO(req12.getRequestId(), SupplyItemType.MEDICAL_KIT, 10.0, depot1.getDepotId())
                        )),
                        new ManualDeliveryStopDTO(2, zoneB.getZoneId(), List.of(
                                new ManualStopAllocationDTO(req13.getRequestId(), SupplyItemType.FOOD_RATIONS, 100.0, depot1.getDepotId())
                        ))
                ),
                "Manual replan notes"
        );

        DeliveryPlanResponseDTO newPlan = deliveryPlanningService.rejectAndCreatePlan(oldPlanId, request);

        assertNotNull(newPlan.getPlanId());
        assertEquals(PlanApprovalStatus.DRAFT, newPlan.getApprovalStatus());
        assertEquals(2, newPlan.getStops().size());

        // Check Stop 1
        assertEquals("Zone A", newPlan.getStops().get(0).getZoneName());
        assertEquals(SupplyItemType.MEDICAL_KIT, newPlan.getStops().get(0).getAllocations().get(0).getSupplyItemType());
        assertEquals(10.0, newPlan.getStops().get(0).getAllocations().get(0).getAllocatedQuantity());

        // Check Stop 2
        assertEquals("Zone B", newPlan.getStops().get(1).getZoneName());
        assertEquals(SupplyItemType.FOOD_RATIONS, newPlan.getStops().get(1).getAllocations().get(0).getSupplyItemType());
        assertEquals(100.0, newPlan.getStops().get(1).getAllocations().get(0).getAllocatedQuantity());

        // Check audit log
        List<DeliveryAuditLogResponseDTO> auditLogs = deliveryPlanningService.getDeliveryAuditLogs();
        assertTrue(auditLogs.stream().anyMatch(a -> oldPlanId.equals(a.getOldPlanId()) && newPlan.getPlanId().equals(a.getNewPlanId())));
    }

    @Test
    @DisplayName("Test 7: Missing sourceDepotId in allocation is rejected with clear error")
    void testMissingSourceDepotIdInAllocationRejected() {
        depotInventoryService.addStock(depot1.getDepotId(), SupplyItemType.MEDICAL_KIT, 150.0, "kits");
        MedicalRequest req12 = createMedicalRequest(zoneA, 10);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(req12.getRequestId()), "Initial Draft"));
        Long oldPlanId = draft.getPlanId();

        // Pass allocation with null sourceDepotId
        RejectAndCreatePlanRequestDTO request = new RejectAndCreatePlanRequestDTO(
                "Missing source depot id",
                "OFFICER_CAROL",
                depot1.getDepotId(),
                List.of(
                        new ManualDeliveryStopDTO(1, zoneA.getZoneId(), List.of(
                                new ManualStopAllocationDTO(req12.getRequestId(), SupplyItemType.MEDICAL_KIT, 10.0, null)
                        ))
                ),
                "Notes"
        );

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                deliveryPlanningService.rejectAndCreatePlan(oldPlanId, request));
        assertEquals("Allocation must specify a source Depot ID", ex.getMessage());
    }
}

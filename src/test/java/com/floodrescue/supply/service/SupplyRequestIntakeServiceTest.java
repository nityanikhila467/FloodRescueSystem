package com.floodrescue.supply.service;

import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.DeliveryMission;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryRecord;
import com.floodrescue.supply.domain.model.DeliveryStop;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.dto.EligibleSupplyRequestDTO;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DisplayName("Person 3: SupplyRequestIntakeService Tests")
class SupplyRequestIntakeServiceTest {

    @Autowired
    private SupplyRequestIntakeService supplyRequestIntakeService;

    @Autowired
    private DepotInventoryService depotInventoryService;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private DeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private DeliveryMissionRepository deliveryMissionRepository;

    @Autowired
    private DeliveryStopAllocationRepository deliveryStopAllocationRepository;

    @Autowired
    private PlanDepotAllocationRepository planDepotAllocationRepository;

    @Autowired
    private DeliveryStopRepository deliveryStopRepository;

    @Autowired
    private DeliveryPlanRepository deliveryPlanRepository;

    @Autowired
    private DeliveryVehicleRepository deliveryVehicleRepository;

    @Autowired
    private DepotRepository depotRepository;

    @Autowired
    private DepotInventoryRepository depotInventoryRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    private Zone zoneA;
    private Zone zoneB;
    private Depot centralDepot;

    @BeforeEach
    void setUp() {
        deliveryRecordRepository.deleteAll();
        deliveryMissionRepository.deleteAll();
        deliveryStopAllocationRepository.deleteAll();
        deliveryStopRepository.deleteAll();
        planDepotAllocationRepository.deleteAll();
        deliveryPlanRepository.deleteAll();
        deliveryVehicleRepository.deleteAll();
        depotInventoryRepository.deleteAll();
        depotRepository.deleteAll();

        zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));
        zoneB = zoneRepository.findByZoneName("Zone B")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone B", "MEDIUM", 8000, 1.8)));

        centralDepot = new Depot("Central Warehouse", "10 Logistics Blvd", zoneA, true);
        centralDepot = depotRepository.save(centralDepot);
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

        emergencyRequestRepository.findAll().stream()
                .filter(r -> "INTAKE_TEST".equals(r.getCorrelationId()))
                .forEach(emergencyRequestRepository::delete);
    }

    private FoodRequest createFoodRequest(Zone zone, int packets, RequestStatus status, Severity severity) {
        FoodRequest req = new FoodRequest(packets, 6, "Standard Rations");
        req.setZone(zone);
        req.setStatus(status);
        req.setSeverity(severity);
        req.setCorrelationId("INTAKE_TEST");
        return emergencyRequestRepository.save(req);
    }

    private WaterRequest createWaterRequest(Zone zone, double litres, RequestStatus status, Severity severity) {
        WaterRequest req = new WaterRequest(litres);
        req.setZone(zone);
        req.setStatus(status);
        req.setSeverity(severity);
        req.setCorrelationId("INTAKE_TEST");
        return emergencyRequestRepository.save(req);
    }

    private MedicalRequest createMedicalRequest(Zone zone, int kits, RequestStatus status, Severity severity) {
        MedicalRequest req = new MedicalRequest(1, 2, kits, "Minor Injuries");
        req.setZone(zone);
        req.setStatus(status);
        req.setSeverity(severity);
        req.setCorrelationId("INTAKE_TEST");
        return emergencyRequestRepository.save(req);
    }

    @Test
    @DisplayName("Request Intake: retrieves eligible food, water, and medical requests")
    void testIntakeEligibleRequests() {
        FoodRequest food = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);
        WaterRequest water = createWaterRequest(zoneA, 250.0, RequestStatus.QUEUED, Severity.MEDIUM);
        MedicalRequest med = createMedicalRequest(zoneB, 20, RequestStatus.QUEUED, Severity.CRITICAL);

        List<EligibleSupplyRequestDTO> eligible = supplyRequestIntakeService.getEligibleSupplyRequests();

        assertTrue(eligible.stream().anyMatch(e -> e.getRequestId().equals(food.getRequestId())));
        assertTrue(eligible.stream().anyMatch(e -> e.getRequestId().equals(water.getRequestId())));
        assertTrue(eligible.stream().anyMatch(e -> e.getRequestId().equals(med.getRequestId())));
    }

    @Test
    @DisplayName("Remaining Demand: accurately subtracts previously delivered quantities")
    void testRemainingDemandCalculation() {
        FoodRequest food = createFoodRequest(zoneA, 200, RequestStatus.QUEUED, Severity.HIGH);

        // Pre-deliver 60 packets using DeliveryRecord
        DeliveryPlan plan = new DeliveryPlan(centralDepot, null, "Route 1", 10.0, 20.0, "Test Plan");
        DeliveryStop stop = new DeliveryStop(1, zoneA, null, "Stop 1");
        plan.addStop(stop);
        deliveryPlanRepository.save(plan);

        DeliveryMission mission = new DeliveryMission(plan, "Field Mission");
        deliveryMissionRepository.save(mission);

        DeliveryRecord record = new DeliveryRecord(mission, stop, food.getRequestId(),
                SupplyItemType.FOOD_RATIONS, 60.0, 60.0, "DRIVER-1", "Delivered partial rations");
        deliveryRecordRepository.save(record);

        // Verify remaining demand calculation
        double delivered = supplyRequestIntakeService.getDeliveredQuantity(food.getRequestId(), SupplyItemType.FOOD_RATIONS);
        assertEquals(60.0, delivered);

        double remaining = supplyRequestIntakeService.getRemainingDemand(food.getRequestId());
        assertEquals(140.0, remaining);

        Optional<EligibleSupplyRequestDTO> opt = supplyRequestIntakeService.getEligibleRequestById(food.getRequestId());
        assertTrue(opt.isPresent());
        assertEquals(200.0, opt.get().getOriginalRequiredQuantity());
        assertEquals(60.0, opt.get().getDeliveredQuantity());
        assertEquals(140.0, opt.get().getRemainingDemand());
    }

    @Test
    @DisplayName("Fully Fulfilled Requests: excluded when delivered equals or exceeds original required demand")
    void testExcludeFullyFulfilledRequests() {
        WaterRequest water = createWaterRequest(zoneA, 100.0, RequestStatus.IN_PROGRESS, Severity.MEDIUM);

        DeliveryPlan plan = new DeliveryPlan(centralDepot, null, "Route 1", 10.0, 20.0, "Test Plan");
        DeliveryStop stop = new DeliveryStop(1, zoneA, null, "Stop 1");
        plan.addStop(stop);
        deliveryPlanRepository.save(plan);

        DeliveryMission mission = new DeliveryMission(plan, "Water Mission");
        deliveryMissionRepository.save(mission);

        // Deliver full 100 litres
        DeliveryRecord record = new DeliveryRecord(mission, stop, water.getRequestId(),
                SupplyItemType.POTABLE_WATER, 100.0, 100.0, "DRIVER-1", "Full drop");
        deliveryRecordRepository.save(record);

        assertEquals(0.0, supplyRequestIntakeService.getRemainingDemand(water.getRequestId()));
        assertFalse(supplyRequestIntakeService.getEligibleRequestById(water.getRequestId()).isPresent());

        List<EligibleSupplyRequestDTO> all = supplyRequestIntakeService.getEligibleSupplyRequests();
        assertFalse(all.stream().anyMatch(r -> r.getRequestId().equals(water.getRequestId())));
    }

    @Test
    @DisplayName("Stock Sufficiency: detects insufficient depot inventory")
    void testStockSufficiencyDetection() {
        // Depot has 50 food packets, but request demands 120
        depotInventoryService.addStock(centralDepot.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0, "packets");

        FoodRequest food = createFoodRequest(zoneA, 120, RequestStatus.QUEUED, Severity.HIGH);

        EligibleSupplyRequestDTO dto = supplyRequestIntakeService.getEligibleRequestById(food.getRequestId()).orElseThrow();
        assertEquals(120.0, dto.getRemainingDemand());
        assertEquals(50.0, dto.getAvailableDepotStock());
        assertFalse(dto.isHasSufficientStock(), "Stock must be marked insufficient when demand > stock");

        // Restock depot to 150 packets -> now sufficient
        depotInventoryService.addStock(centralDepot.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");

        EligibleSupplyRequestDTO updatedDto = supplyRequestIntakeService.getEligibleRequestById(food.getRequestId()).orElseThrow();
        assertEquals(150.0, updatedDto.getAvailableDepotStock());
        assertTrue(updatedDto.isHasSufficientStock(), "Stock must be marked sufficient when stock >= demand");
    }

    @Test
    @DisplayName("Filtering: filters by zone, supply type, and severity")
    void testFilterEligibleRequests() {
        FoodRequest foodA = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);
        FoodRequest foodB = createFoodRequest(zoneB, 80, RequestStatus.QUEUED, Severity.MEDIUM);
        WaterRequest waterA = createWaterRequest(zoneA, 300.0, RequestStatus.QUEUED, Severity.HIGH);

        // Filter by Zone A
        List<EligibleSupplyRequestDTO> inZoneA = supplyRequestIntakeService.getEligibleSupplyRequests(
                zoneA.getZoneId(), null, null);
        assertTrue(inZoneA.stream().anyMatch(r -> r.getRequestId().equals(foodA.getRequestId())));
        assertTrue(inZoneA.stream().anyMatch(r -> r.getRequestId().equals(waterA.getRequestId())));
        assertFalse(inZoneA.stream().anyMatch(r -> r.getRequestId().equals(foodB.getRequestId())));

        // Filter by SupplyItemType.FOOD_RATIONS
        List<EligibleSupplyRequestDTO> foodOnly = supplyRequestIntakeService.getEligibleSupplyRequests(
                null, SupplyItemType.FOOD_RATIONS, null);
        assertTrue(foodOnly.stream().anyMatch(r -> r.getRequestId().equals(foodA.getRequestId())));
        assertTrue(foodOnly.stream().anyMatch(r -> r.getRequestId().equals(foodB.getRequestId())));
        assertFalse(foodOnly.stream().anyMatch(r -> r.getRequestId().equals(waterA.getRequestId())));

        // Filter by Severity.MEDIUM
        List<EligibleSupplyRequestDTO> mediumOnly = supplyRequestIntakeService.getEligibleSupplyRequests(
                null, null, Severity.MEDIUM);
        assertEquals(1, mediumOnly.stream().filter(r -> r.getRequestId().equals(foodB.getRequestId())).count());
    }
}

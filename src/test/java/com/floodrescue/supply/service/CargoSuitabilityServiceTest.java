package com.floodrescue.supply.service;

import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.value.CargoLoad;
import com.floodrescue.supply.dto.CargoSuitabilityResultDTO;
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
@DisplayName("Person 3: CargoSuitabilityService Tests")
class CargoSuitabilityServiceTest {

    @Autowired
    private CargoSuitabilityService cargoSuitabilityService;

    @Autowired
    private DeliveryPlanningService deliveryPlanningService;

    @Autowired
    private DepotInventoryService depotInventoryService;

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
    private ZoneRepository zoneRepository;

    private Zone zoneA;
    private Depot depot;

    @BeforeEach
    void setUp() {
        cleanup();

        zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));

        depot = new Depot("Suitability Test Depot", "100 Logistics Park", zoneA, true);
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
                .filter(r -> "SUITABILITY_TEST".equals(r.getCorrelationId()))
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
        req.setCorrelationId("SUITABILITY_TEST");
        return emergencyRequestRepository.save(req);
    }

    private WaterRequest createWaterRequest(Zone zone, double litres) {
        WaterRequest req = new WaterRequest(litres);
        req.setZone(zone);
        req.setStatus(RequestStatus.QUEUED);
        req.setSeverity(Severity.HIGH);
        req.setCorrelationId("SUITABILITY_TEST");
        return emergencyRequestRepository.save(req);
    }

    private MedicalRequest createMedicalRequest(Zone zone, int kits) {
        MedicalRequest req = new MedicalRequest(1, 2, kits, "Minor Injuries");
        req.setZone(zone);
        req.setStatus(RequestStatus.QUEUED);
        req.setSeverity(Severity.HIGH);
        req.setCorrelationId("SUITABILITY_TEST");
        return emergencyRequestRepository.save(req);
    }

    @Test
    @DisplayName("Cargo Suitability: Suitable by both weight and volume")
    void testVehicleSuitableByWeightAndVolume() {
        // Stock depot: 200 food packets (100 kg, 0.2 m³)
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");
        FoodRequest foodReq = createFoodRequest(zoneA, 200);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(foodReq.getRequestId()), "Suitability Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_A");

        DeliveryPlan plan = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();

        // Medium truck: max 3000 kg, 10.0 m³
        DeliveryVehicle truck = deliveryVehicleRepository.save(new DeliveryVehicle(
                "SUIT-TRK-1", VehicleType.MEDIUM_TRUCK, 3000.0, 10.0, true, true, "Suitable Truck"));

        CargoSuitabilityResultDTO result = cargoSuitabilityService.checkSuitability(plan, truck);

        assertTrue(result.isSuitable());
        assertTrue(result.isWeightFit());
        assertTrue(result.isVolumeFit());
        assertEquals(100.0, result.getTotalCargoWeightKg()); // 200 * 0.5 kg
        assertEquals(0.2, result.getTotalCargoVolumeM3(), 0.001); // 200 * 0.001 m3
        assertNull(result.getRejectionReason());
    }

    @Test
    @DisplayName("Cargo Suitability: Vehicle rejected for excess weight")
    void testVehicleRejectedForExcessWeight() {
        // Heavy cargo: 2000 litres of water = 2000 kg, 2.0 m³
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.POTABLE_WATER, 2000.0, "litres");
        WaterRequest waterReq = createWaterRequest(zoneA, 2000.0);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(waterReq.getRequestId()), "Heavy Water Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_A");

        DeliveryPlan plan = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();

        // Light van: max 1000 kg, 5.0 m³ (volume fits, weight fails)
        DeliveryVehicle lightVan = deliveryVehicleRepository.save(new DeliveryVehicle(
                "VAN-TOO-LIGHT", VehicleType.LIGHT_VAN, 1000.0, 5.0, true, true, "Small Van"));

        CargoSuitabilityResultDTO result = cargoSuitabilityService.checkSuitability(plan, lightVan);

        assertFalse(result.isSuitable());
        assertFalse(result.isWeightFit(), "Weight must NOT fit");
        assertTrue(result.isVolumeFit(), "Volume fits but weight must fail");
        assertNotNull(result.getRejectionReason());
        assertTrue(result.getRejectionReason().contains("weight (2000.0 kg) exceeds vehicle maximum weight capacity (1000.0 kg)"));
    }

    @Test
    @DisplayName("Cargo Suitability: Vehicle rejected for excess volume")
    void testVehicleRejectedForExcessVolume() {
        // High volume, low weight cargo: 500 medical kits = 500 * 0.008 = 4.0 m³, 500 * 2 kg = 1000 kg
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.MEDICAL_KIT, 500.0, "kits");
        MedicalRequest medReq = createMedicalRequest(zoneA, 500);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(List.of(medReq.getRequestId()), "Bulky Medical Plan"));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_A");

        DeliveryPlan plan = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();

        // Vehicle with high weight limit (2000 kg) but small volume capacity (2.5 m³)
        DeliveryVehicle compactVehicle = deliveryVehicleRepository.save(new DeliveryVehicle(
                "COMPACT-CARGO", VehicleType.MEDIUM_TRUCK, 2000.0, 2.5, true, true, "Compact Heavy"));

        CargoSuitabilityResultDTO result = cargoSuitabilityService.checkSuitability(plan, compactVehicle);

        assertFalse(result.isSuitable());
        assertTrue(result.isWeightFit(), "Weight fits");
        assertFalse(result.isVolumeFit(), "Volume must NOT fit");
        assertNotNull(result.getRejectionReason());
        assertTrue(result.getRejectionReason().contains("volume (4.000 m³) exceeds vehicle maximum volumetric capacity (2.500 m³)"));
    }

    @Test
    @DisplayName("Cargo Suitability: Multiple supply types combined in aggregate cargo calculation")
    void testMultipleSupplyTypesCombinedInCargoCalculation() {
        // Combined load:
        // 100 food packets = 50.0 kg, 0.100 m³
        // 500 litres water = 500.0 kg, 0.500 m³
        // 25 medical kits  = 50.0 kg, 0.200 m³
        // Total Weight = 600.0 kg, Total Volume = 0.800 m³
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.POTABLE_WATER, 500.0, "litres");
        depotInventoryService.addStock(depot.getDepotId(), SupplyItemType.MEDICAL_KIT, 25.0, "kits");

        FoodRequest foodReq = createFoodRequest(zoneA, 100);
        WaterRequest waterReq = createWaterRequest(zoneA, 500.0);
        MedicalRequest medReq = createMedicalRequest(zoneA, 25);

        DeliveryPlanResponseDTO draft = deliveryPlanningService.createDraftDeliveryPlan(
                new CreateDeliveryPlanRequestDTO(
                        List.of(foodReq.getRequestId(), waterReq.getRequestId(), medReq.getRequestId()),
                        "Multi-Supply Combined Plan"
                ));
        deliveryPlanningService.approveDeliveryPlan(draft.getPlanId(), "OFFICER_MULTI");

        DeliveryPlan plan = deliveryPlanRepository.findById(draft.getPlanId()).orElseThrow();
        CargoLoad load = cargoSuitabilityService.calculatePlanCargoLoad(plan);

        assertEquals(100, load.getFoodPackets());
        assertEquals(500.0, load.getWaterLitres());
        assertEquals(25, load.getMedicalKits());
        assertEquals(600.0, load.getTotalWeightKg(), 0.01);
        assertEquals(0.800, load.getTotalVolumeM3(), 0.001);

        // Fits a medium truck (1500 kg, 3.0 m³)
        DeliveryVehicle truck = deliveryVehicleRepository.save(new DeliveryVehicle(
                "TRK-MULTI", VehicleType.MEDIUM_TRUCK, 1500.0, 3.0, true, true, "Combined Truck"));

        CargoSuitabilityResultDTO suit = cargoSuitabilityService.checkSuitability(plan, truck);
        assertTrue(suit.isSuitable());
        assertEquals(600.0, suit.getTotalCargoWeightKg());
        assertEquals(0.800, suit.getTotalCargoVolumeM3(), 0.001);
    }
}

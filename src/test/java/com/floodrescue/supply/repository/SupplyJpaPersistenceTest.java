package com.floodrescue.supply.repository;

import com.floodrescue.model.Zone;
import com.floodrescue.repository.EmergencyRequestRepository;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
@DisplayName("Person 3: Supply JPA Persistence & H2 Compatibility Tests")
class SupplyJpaPersistenceTest {

    @Autowired
    private DepotRepository depotRepository;

    @Autowired
    private DepotInventoryRepository depotInventoryRepository;

    @Autowired
    private DeliveryVehicleRepository deliveryVehicleRepository;

    @Autowired
    private DeliveryPlanRepository deliveryPlanRepository;

    @Autowired
    private DeliveryStopRepository deliveryStopRepository;

    @Autowired
    private DeliveryMissionRepository deliveryMissionRepository;

    @Autowired
    private DeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Test
    @Transactional
    @DisplayName("Depot & Inventory: persist, query, and enforce unique depot-item constraint")
    void testDepotAndInventoryPersistence() {
        // Query canonical Zone A seeded from data.sql
        Zone zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));

        Depot depot = new Depot("Regional Warehouse Alpha", "100 Logistics Blvd", zoneA, true);
        Depot savedDepot = depotRepository.save(depot);
        assertNotNull(savedDepot.getDepotId());

        DepotInventory invFood = new DepotInventory(savedDepot, SupplyItemType.FOOD_RATIONS, 2000.0, 0.0, "packets");
        DepotInventory invWater = new DepotInventory(savedDepot, SupplyItemType.POTABLE_WATER, 5000.0, 0.0, "litres");
        depotInventoryRepository.save(invFood);
        depotInventoryRepository.save(invWater);

        List<DepotInventory> stockList = depotInventoryRepository.findByDepotDepotId(savedDepot.getDepotId());
        assertEquals(2, stockList.size());

        Optional<DepotInventory> foundFood = depotInventoryRepository
                .findByDepotDepotIdAndSupplyItemType(savedDepot.getDepotId(), SupplyItemType.FOOD_RATIONS);
        assertTrue(foundFood.isPresent());
        assertEquals(2000.0, foundFood.get().getAvailableQuantity(), 0.001);

        // Verification of unique constraint: duplicate item at same depot must fail
        DepotInventory duplicateFood = new DepotInventory(savedDepot, SupplyItemType.FOOD_RATIONS, 500.0, 0.0, "packets");
        assertThrows(DataIntegrityViolationException.class, () -> {
            depotInventoryRepository.saveAndFlush(duplicateFood);
        });
    }

    @Test
    @Transactional
    @DisplayName("DeliveryVehicle: persist, lookup by registration and availability filter")
    void testDeliveryVehiclePersistence() {
        DeliveryVehicle van = new DeliveryVehicle("VAN-01", VehicleType.LIGHT_VAN, 1200.0, 6.0, true, true, "Rapid Response Van");
        DeliveryVehicle truck = new DeliveryVehicle("TRK-01", VehicleType.MEDIUM_TRUCK, 4000.0, 18.0, false, true, "Heavy Cargo Truck");

        deliveryVehicleRepository.save(van);
        deliveryVehicleRepository.save(truck);

        List<DeliveryVehicle> availableVehicles = deliveryVehicleRepository.findByActiveTrueAndAvailableTrue();
        assertTrue(availableVehicles.stream().anyMatch(v -> "VAN-01".equals(v.getRegistrationNumber())));
        assertTrue(availableVehicles.stream().noneMatch(v -> "TRK-01".equals(v.getRegistrationNumber())));

        Optional<DeliveryVehicle> byReg = deliveryVehicleRepository.findByRegistrationNumber("TRK-01");
        assertTrue(byReg.isPresent());
        assertEquals(4000.0, byReg.get().getMaxCargoWeightKg(), 0.001);
    }

    @Test
    @Transactional
    @DisplayName("DeliveryPlan & Stops: multi-stop route referencing canonical Zone entities")
    void testDeliveryPlanAndStopsPersistence() {
        Zone zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));
        Zone zoneB = zoneRepository.findByZoneName("Zone B")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone B", "MEDIUM", 45000, 1.2)));

        Depot depot = depotRepository.save(new Depot("Staging Depot", "Pier 4", null, true));
        DeliveryVehicle vehicle = deliveryVehicleRepository.save(new DeliveryVehicle("TRK-02", VehicleType.MEDIUM_TRUCK, 3500.0, 15.0, true, true, "Truck 2"));

        DeliveryPlan plan = new DeliveryPlan(depot, vehicle, "Depot -> Zone A -> Zone B", 22.4, 50.0, "Multi-zone morning run");

        DeliveryStop stop1 = new DeliveryStop(plan, 1, zoneA, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(1), "First Drop");
        DeliveryStop stop2 = new DeliveryStop(plan, 2, zoneB, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(2), "Second Drop");

        plan.addStop(stop1);
        plan.addStop(stop2);

        DeliveryPlan savedPlan = deliveryPlanRepository.save(plan);
        assertNotNull(savedPlan.getPlanId());
        assertEquals(2, savedPlan.getTotalPlannedStops());

        List<DeliveryStop> loadedStops = deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(savedPlan.getPlanId());
        assertEquals(2, loadedStops.size());
        assertEquals("Zone A", loadedStops.get(0).getZone().getZoneName());
        assertEquals("Zone B", loadedStops.get(1).getZone().getZoneName());
    }

    @Test
    @Transactional
    @DisplayName("DeliveryMission & DeliveryRecords: partial deliveries across multiple records for same canonical request ID")
    void testDeliveryMissionAndMultipleRecordsPersistence() {
        Zone zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));

        Depot depot = depotRepository.save(new Depot("Depot Central", "Main Hub", null, true));
        DeliveryPlan plan = new DeliveryPlan(depot, null, "Route Alpha", 10.0, 25.0, "Delivery Plan");
        DeliveryStop stop1 = new DeliveryStop(plan, 1, zoneA, DeliveryStopStatus.PENDING, LocalDateTime.now().plusHours(1), "Drop A");
        plan.addStop(stop1);
        deliveryPlanRepository.save(plan);

        // Plan approval
        plan.approve("COMMANDER_JOHN");
        deliveryPlanRepository.save(plan);

        // Create mission
        DeliveryMission mission = new DeliveryMission(plan, "Mission 01");
        mission.dispatch();
        DeliveryMission savedMission = deliveryMissionRepository.save(mission);
        assertNotNull(savedMission.getMissionId());
        assertEquals(DeliveryStatus.DISPATCHED, savedMission.getDeliveryStatus());

        // Canonical Request ID 999L (Simulating Person 1 FoodRequest)
        Long canonicalRequestId = 999L;

        // Partial Delivery 1: 50 packets delivered of 100
        DeliveryRecord record1 = new DeliveryRecord(
                savedMission, stop1, canonicalRequestId,
                SupplyItemType.FOOD_RATIONS, 100.0, 50.0,
                "DRIVER_ALICE", "Trip 1 delivered half"
        );
        deliveryRecordRepository.save(record1);

        // Partial Delivery 2: 50 packets delivered to complete request
        DeliveryRecord record2 = new DeliveryRecord(
                savedMission, stop1, canonicalRequestId,
                SupplyItemType.FOOD_RATIONS, 50.0, 50.0,
                "DRIVER_ALICE", "Trip 2 delivered remaining half"
        );
        deliveryRecordRepository.save(record2);

        // Verify query by canonical requestId returns BOTH records
        List<DeliveryRecord> recordsForRequest = deliveryRecordRepository.findByRequestId(canonicalRequestId);
        assertEquals(2, recordsForRequest.size());

        double totalDelivered = recordsForRequest.stream()
                .mapToDouble(DeliveryRecord::getActualDeliveredQuantity)
                .sum();
        assertEquals(100.0, totalDelivered, 0.001);
    }

    @Test
    @Transactional
    @DisplayName("Non-Destructive Boundary: Person 1 tables remain intact when Person 3 operates")
    void testNonDestructiveDatabaseBoundary() {
        // Person 1's Zone count should match seed data (Zone A, B, C, D)
        List<Zone> zones = zoneRepository.findAll();
        assertTrue(zones.size() >= 4, "Pre-seeded Person 1 zones must be present");

        // Verify Person 1 requests can be queried without interference
        long requestCountBefore = emergencyRequestRepository.count();

        // Person 3 operations
        Depot d = depotRepository.save(new Depot("Standalone Depot", "Road 1", null, true));
        assertNotNull(d.getDepotId());

        long requestCountAfter = emergencyRequestRepository.count();
        assertEquals(requestCountBefore, requestCountAfter, "Person 1 emergency requests table must not be mutated");
    }
}


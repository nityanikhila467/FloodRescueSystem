package com.floodrescue.supply.domain;

import com.floodrescue.model.Zone;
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
import com.floodrescue.supply.domain.value.CargoLoad;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Person 3: Supply Domain Entities Unit Tests")
class SupplyDomainModelTest {

    @Test
    @DisplayName("Depot: instantiation, validation and bidirectional inventory relationship")
    void testDepotEntity() {
        Zone zoneA = new Zone(1, "Zone A", "HIGH", 12000, 2.5);
        Depot depot = new Depot("North Supply Hub", "42 Logistics Ave", zoneA, true);

        assertEquals("North Supply Hub", depot.getDepotName());
        assertEquals("42 Logistics Ave", depot.getAddress());
        assertEquals(1, depot.getZoneId());
        assertEquals("Zone A", depot.getZoneName());
        assertTrue(depot.isActive());
        assertTrue(depot.getInventories().isEmpty());

        // Bidirectional relationship
        DepotInventory inv = new DepotInventory(depot, SupplyItemType.FOOD_RATIONS, 1000.0);
        depot.addInventory(inv);

        assertEquals(1, depot.getInventories().size());
        assertSame(depot, inv.getDepot());

        depot.removeInventory(inv);
        assertTrue(depot.getInventories().isEmpty());
        assertNull(inv.getDepot());

        // Name validation
        assertThrows(IllegalArgumentException.class, () -> depot.setDepotName(""));
        assertThrows(IllegalArgumentException.class, () -> depot.setDepotName(null));
    }

    @Test
    @DisplayName("DepotInventory: non-negative quantities, reserve, release and deduct operations")
    void testDepotInventoryOperations() {
        Depot depot = new Depot("Central Depot", "1 Main St", null, true);
        DepotInventory inv = new DepotInventory(depot, SupplyItemType.POTABLE_WATER, 500.0, 0.0, "litres");

        assertEquals(500.0, inv.getAvailableQuantity(), 0.001);
        assertEquals(0.0, inv.getReservedQuantity(), 0.001);
        assertEquals(500.0, inv.getTotalQuantity(), 0.001);

        // Reserve 200 litres
        assertTrue(inv.reserve(200.0));
        assertEquals(300.0, inv.getAvailableQuantity(), 0.001);
        assertEquals(200.0, inv.getReservedQuantity(), 0.001);

        // Reserve more than available fails
        assertFalse(inv.reserve(350.0));
        assertEquals(300.0, inv.getAvailableQuantity(), 0.001);

        // Release 50 litres
        inv.release(50.0);
        assertEquals(350.0, inv.getAvailableQuantity(), 0.001);
        assertEquals(150.0, inv.getReservedQuantity(), 0.001);

        // Deduct 100 litres upon confirmed delivery
        inv.deduct(100.0);
        assertEquals(350.0, inv.getAvailableQuantity(), 0.001);
        assertEquals(50.0, inv.getReservedQuantity(), 0.001);
        assertEquals(400.0, inv.getTotalQuantity(), 0.001);

        // Restock 600 litres
        inv.restock(600.0);
        assertEquals(950.0, inv.getAvailableQuantity(), 0.001);

        // Negative quantity validations
        assertThrows(IllegalArgumentException.class, () -> inv.setAvailableQuantity(-10.0));
        assertThrows(IllegalArgumentException.class, () -> inv.setReservedQuantity(-1.0));
        assertThrows(IllegalArgumentException.class, () -> inv.restock(-5.0));
    }

    @Test
    @DisplayName("DeliveryVehicle: validation, payload limits and canCarry evaluation")
    void testDeliveryVehicleEntity() {
        DeliveryVehicle truck = new DeliveryVehicle(
                "TRK-01",
                VehicleType.MEDIUM_TRUCK,
                3500.0, // 3500 kg
                15.0,   // 15 m³
                true,
                true,
                "Medium Cargo Truck Alpha"
        );

        assertEquals("TRK-01", truck.getRegistrationNumber());
        assertEquals(VehicleType.MEDIUM_TRUCK, truck.getVehicleType());
        assertTrue(truck.isAvailable());
        assertTrue(truck.isActive());

        // Light payload fits
        CargoLoad fitLoad = CargoLoad.compute(1000, 1000.0, 50); // 500kg + 1000kg + 100kg = 1600kg, ~2.4 m³
        assertTrue(truck.canCarry(fitLoad));

        // Excess weight rejected
        CargoLoad heavyLoad = new CargoLoad(5000, 2000.0, 100, 4500.0, 8.0); // 4500kg > 3500kg
        assertFalse(truck.canCarry(heavyLoad));

        // Excess volume rejected
        CargoLoad bulkyLoad = new CargoLoad(100, 100.0, 10, 500.0, 18.0); // 18m³ > 15m³
        assertFalse(truck.canCarry(bulkyLoad));

        // Validation
        assertThrows(IllegalArgumentException.class, () -> truck.setRegistrationNumber(""));
        assertThrows(IllegalArgumentException.class, () -> truck.setMaxCargoWeightKg(0.0));
        assertThrows(IllegalArgumentException.class, () -> truck.setMaxCargoVolumeM3(-1.0));
    }

    @Test
    @DisplayName("DeliveryPlan: lifecycle approval transitions, multiple stops, and post-approval lock")
    void testDeliveryPlanLifecycleAndStops() {
        Depot depot = new Depot("West Depot", "9 River Way", null, true);
        DeliveryVehicle vehicle = new DeliveryVehicle("VAN-01", VehicleType.LIGHT_VAN, 1000.0, 5.0, true, true, "Van");
        DeliveryPlan plan = new DeliveryPlan(depot, vehicle, "Depot -> Zone A -> Zone B", 18.2, 45.0, "Priority delivery");

        assertEquals(PlanApprovalStatus.DRAFT, plan.getApprovalStatus());
        assertFalse(plan.isApproved());
        assertEquals(0, plan.getTotalPlannedStops());

        Zone zoneA = new Zone(1, "Zone A", "HIGH", 10000, 2.0);
        Zone zoneB = new Zone(2, "Zone B", "MEDIUM", 8000, 1.2);

        DeliveryStop stop1 = new DeliveryStop(1, zoneA, null, "Stop 1");
        DeliveryStop stop2 = new DeliveryStop(2, zoneB, null, "Stop 2");

        plan.addStop(stop1);
        plan.addStop(stop2);

        assertEquals(2, plan.getStops().size());
        assertEquals(2, plan.getTotalPlannedStops());
        assertSame(plan, stop1.getDeliveryPlan());

        // Approve plan
        plan.approve("DISPATCHER_SARAH");
        assertTrue(plan.isApproved());
        assertEquals("DISPATCHER_SARAH", plan.getApprovedBy());
        assertNotNull(plan.getApprovedAt());

        // Re-approving is idempotent
        plan.approve("ANOTHER_ACTOR");
        assertEquals("DISPATCHER_SARAH", plan.getApprovedBy());

        // Approved plan cannot be rejected
        assertThrows(IllegalStateException.class, () -> plan.reject("Too late"));

        // Plan can be expired
        plan.expire("Weather worsened");
        assertEquals(PlanApprovalStatus.EXPIRED, plan.getApprovalStatus());
    }

    @Test
    @DisplayName("DeliveryStop: sequence validation and arrival status transitions")
    void testDeliveryStopOperations() {
        Zone zone = new Zone(3, "Zone C", "CRITICAL", 15000, 3.2);
        DeliveryStop stop = new DeliveryStop(1, zone, null, "Urgent drop");

        assertEquals(1, stop.getStopSequence());
        assertEquals(DeliveryStopStatus.PENDING, stop.getStatus());
        assertEquals("Zone C", stop.getZoneName());

        stop.markArrived();
        assertEquals(DeliveryStopStatus.ARRIVED, stop.getStatus());
        assertNotNull(stop.getActualArrivalTime());

        stop.markDelivered();
        assertEquals(DeliveryStopStatus.DELIVERED, stop.getStatus());

        // Sequence must be positive
        assertThrows(IllegalArgumentException.class, () -> stop.setStopSequence(0));
        assertThrows(IllegalArgumentException.class, () -> stop.setStopSequence(-1));
        assertThrows(IllegalArgumentException.class, () -> stop.setZone(null));
    }

    @Test
    @DisplayName("DeliveryMission: execution milestones (dispatch, in-transit, complete, cancel)")
    void testDeliveryMissionMilestones() {
        DeliveryPlan plan = new DeliveryPlan();
        DeliveryMission mission = new DeliveryMission(plan, "Execution mission 1");

        assertEquals(DeliveryStatus.PLANNED, mission.getDeliveryStatus());
        assertNull(mission.getDispatchTime());
        assertNull(mission.getCompletionTime());

        mission.dispatch();
        assertEquals(DeliveryStatus.DISPATCHED, mission.getDeliveryStatus());
        assertNotNull(mission.getDispatchTime());

        mission.markInTransit();
        assertEquals(DeliveryStatus.IN_TRANSIT, mission.getDeliveryStatus());

        mission.complete();
        assertEquals(DeliveryStatus.DELIVERED, mission.getDeliveryStatus());
        assertNotNull(mission.getCompletionTime());

        // Cannot dispatch an already completed mission
        assertThrows(IllegalStateException.class, mission::dispatch);

        // Cancel test
        DeliveryMission mission2 = new DeliveryMission(plan, "Mission 2");
        mission2.cancel("Road blockage");
        assertEquals(DeliveryStatus.CANCELLED, mission2.getDeliveryStatus());
    }

    @Test
    @DisplayName("DeliveryRecord: multiple records per canonical request, partial delivery accounting")
    void testDeliveryRecordPartialAccounting() {
        DeliveryPlan plan = new DeliveryPlan();
        DeliveryMission mission = new DeliveryMission(plan, "Mission");
        Zone zone = new Zone(1, "Zone A", "HIGH", 5000, 1.5);
        DeliveryStop stop = new DeliveryStop(1, zone, null, "Stop 1");

        Long canonicalFoodRequestId = 101L;

        // Trip 1 delivers 60 of 100 food packets (partial delivery)
        DeliveryRecord drop1 = new DeliveryRecord(
                mission, stop, canonicalFoodRequestId,
                SupplyItemType.FOOD_RATIONS, 100.0, 60.0,
                "DRIVER_BOB", "Delivered partial rations"
        );

        assertEquals(101L, drop1.getRequestId());
        assertEquals(SupplyItemType.FOOD_RATIONS, drop1.getSupplyItemType());
        assertEquals(100.0, drop1.getPlannedQuantity(), 0.001);
        assertEquals(60.0, drop1.getActualDeliveredQuantity(), 0.001);
        assertFalse(drop1.isFullyDelivered());
        assertEquals(40.0, drop1.getUndeliveredQuantity(), 0.001);

        // Trip 2 delivers remaining 40 food packets for the SAME canonical request
        DeliveryRecord drop2 = new DeliveryRecord(
                mission, stop, canonicalFoodRequestId,
                SupplyItemType.FOOD_RATIONS, 40.0, 40.0,
                "DRIVER_BOB", "Delivered final batch"
        );

        assertEquals(101L, drop2.getRequestId());
        assertTrue(drop2.isFullyDelivered());
        assertEquals(0.0, drop2.getUndeliveredQuantity(), 0.001);

        // Validations
        assertThrows(IllegalArgumentException.class, () -> drop1.setRequestId(null));
        assertThrows(IllegalArgumentException.class, () -> drop1.setPlannedQuantity(-10.0));
        assertThrows(IllegalArgumentException.class, () -> drop1.setActualDeliveredQuantity(-5.0));
        assertThrows(IllegalArgumentException.class, () -> drop1.setSupplyItemType(null));
    }
}


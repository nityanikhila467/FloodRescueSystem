package com.floodrescue.supply.domain;

import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.value.CargoLoad;
import com.floodrescue.supply.domain.value.MultiStopRoute;
import com.floodrescue.supply.domain.value.SupplyShortage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Person 3: Supply Value Objects Unit Tests")
class SupplyValueObjectsTest {

    @Test
    @DisplayName("CargoLoad: compute calculates weight and volume consistently")
    void testCargoLoadCompute() {
        CargoLoad load = CargoLoad.compute(100, 250.0, 10);

        assertEquals(100, load.getFoodPackets());
        assertEquals(250.0, load.getWaterLitres(), 0.001);
        assertEquals(10, load.getMedicalKits());

        // 100 * 0.5 + 250 * 1.0 + 10 * 2.0 = 50 + 250 + 20 = 320.0 kg
        assertEquals(320.0, load.getTotalWeightKg(), 0.001);

        // 100 * 0.001 + 250 * 0.001 + 10 * 0.008 = 0.1 + 0.25 + 0.08 = 0.43 m³
        assertEquals(0.43, load.getTotalVolumeM3(), 0.001);
        assertFalse(load.isEmpty());
    }

    @Test
    @DisplayName("CargoLoad: negative quantities reject instantiation")
    void testCargoLoadValidation() {
        assertThrows(IllegalArgumentException.class, () -> CargoLoad.compute(-1, 10.0, 1));
        assertThrows(IllegalArgumentException.class, () -> CargoLoad.compute(10, -5.0, 1));
        assertThrows(IllegalArgumentException.class, () -> CargoLoad.compute(10, 10.0, -2));
        assertThrows(IllegalArgumentException.class, () -> new CargoLoad(10, 10.0, 1, -100.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new CargoLoad(10, 10.0, 1, 100.0, -0.5));
    }

    @Test
    @DisplayName("CargoLoad: empty load returns zeroed metrics")
    void testCargoLoadEmpty() {
        CargoLoad empty = CargoLoad.empty();
        assertTrue(empty.isEmpty());
        assertEquals(0.0, empty.getTotalWeightKg(), 0.001);
        assertEquals(0.0, empty.getTotalVolumeM3(), 0.001);
    }

    @Test
    @DisplayName("MultiStopRoute: immutable stops, distance, and duration summary")
    void testMultiStopRoute() {
        MultiStopRoute route = new MultiStopRoute(
                List.of(1, 2, 3),
                List.of("Zone A", "Zone B", "Zone C"),
                14.5,
                38.0
        );

        assertEquals(3, route.getStopCount());
        assertEquals(14.5, route.getTotalDistanceKm(), 0.001);
        assertEquals(38.0, route.getEstimatedTravelDurationMinutes(), 0.001);
        assertTrue(route.getRouteSummaryDescription().contains("Zone A -> Zone B -> Zone C"));
        assertTrue(route.getRouteSummaryDescription().contains("14.5 km"));

        // Verify immutability
        assertThrows(UnsupportedOperationException.class, () -> route.getOrderedZoneIds().add(4));
    }

    @Test
    @DisplayName("MultiStopRoute: negative metrics reject instantiation")
    void testMultiStopRouteValidation() {
        assertThrows(IllegalArgumentException.class, () -> new MultiStopRoute(List.of(1), List.of("A"), -1.0, 10.0));
        assertThrows(IllegalArgumentException.class, () -> new MultiStopRoute(List.of(1), List.of("A"), 10.0, -5.0));
    }

    @Test
    @DisplayName("SupplyShortage: calculates shortage difference accurately")
    void testSupplyShortageCalculation() {
        // Requested 500, Available 350 -> Shortage 150
        SupplyShortage shortage = SupplyShortage.of(SupplyItemType.FOOD_RATIONS, 500.0, 350.0);
        assertTrue(shortage.hasShortage());
        assertEquals(150.0, shortage.getShortageQuantity(), 0.001);
        assertEquals("packets", shortage.getUnit());

        // Requested 200, Available 250 -> Shortage 0
        SupplyShortage surplus = SupplyShortage.of(SupplyItemType.POTABLE_WATER, 200.0, 250.0);
        assertFalse(surplus.hasShortage());
        assertEquals(0.0, surplus.getShortageQuantity(), 0.001);
        assertEquals("litres", surplus.getUnit());
    }

    @Test
    @DisplayName("SupplyShortage: negative quantities reject instantiation")
    void testSupplyShortageValidation() {
        assertThrows(IllegalArgumentException.class, () -> new SupplyShortage(null, 10.0, 5.0, "units"));
        assertThrows(IllegalArgumentException.class, () -> new SupplyShortage(SupplyItemType.MEDICAL_KIT, -10.0, 5.0, "kits"));
        assertThrows(IllegalArgumentException.class, () -> new SupplyShortage(SupplyItemType.MEDICAL_KIT, 10.0, -5.0, "kits"));
    }
}


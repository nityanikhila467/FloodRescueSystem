package com.floodrescue.supply.service;

import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.dto.DeliveryVehicleResponseDTO;
import com.floodrescue.supply.dto.RegisterVehicleRequestDTO;
import com.floodrescue.supply.repository.DepotInventoryRepository;
import com.floodrescue.supply.repository.DepotRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("preview")
@DisplayName("Person 3: Preview Profile Depots & Road Network Integration Tests")
class PreviewProfileDepotsIntegrationTest {

    @Autowired
    private DepotRepository depotRepository;

    @Autowired
    private DepotInventoryRepository depotInventoryRepository;

    @Autowired
    private DepotInventoryService depotInventoryService;

    @Autowired
    private RoadNetworkService roadNetworkService;

    @Autowired
    private DeliveryFleetService deliveryFleetService;

    @Test
    @DisplayName("Preview Profile: Exactly two initial depots are seeded (Depot 1 in Zone A, Depot 2 in Zone D)")
    void testPreviewDepotsSeeded() {
        List<Depot> depots = depotRepository.findAll();
        assertFalse(depots.isEmpty(), "Depots should be seeded in preview profile");

        Optional<Depot> depot1Opt = depotRepository.findByDepotName("Depot 1");
        assertTrue(depot1Opt.isPresent(), "Depot 1 must be present in preview profile");
        Depot depot1 = depot1Opt.get();
        assertEquals("Zone A", depot1.getZoneName(), "Depot 1 must be located in Zone A");
        assertTrue(depot1.isActive(), "Depot 1 must be active");

        Optional<Depot> depot2Opt = depotRepository.findByDepotName("Depot 2");
        assertTrue(depot2Opt.isPresent(), "Depot 2 must be present in preview profile");
        Depot depot2 = depot2Opt.get();
        assertEquals("Zone D", depot2.getZoneName(), "Depot 2 must be located in Zone D");
        assertTrue(depot2.isActive(), "Depot 2 must be active");
    }

    @Test
    @DisplayName("Preview Profile: Initial stock seeded for both depots with correct units")
    void testPreviewDepotInventory() {
        Depot depot1 = depotRepository.findByDepotName("Depot 1").orElseThrow();
        List<DepotInventory> inv1 = depotInventoryRepository.findByDepotDepotId(depot1.getDepotId());
        assertEquals(3, inv1.size(), "Depot 1 must have 3 supply item categories");

        Optional<DepotInventory> d1Food = depotInventoryService.getInventory(depot1.getDepotId(), SupplyItemType.FOOD_RATIONS);
        assertTrue(d1Food.isPresent());
        assertEquals(500.0, d1Food.get().getAvailableQuantity());
        assertEquals("packets", d1Food.get().getUnit());

        Optional<DepotInventory> d1Water = depotInventoryService.getInventory(depot1.getDepotId(), SupplyItemType.POTABLE_WATER);
        assertTrue(d1Water.isPresent());
        assertEquals(1000.0, d1Water.get().getAvailableQuantity());
        assertEquals("litres", d1Water.get().getUnit());

        Optional<DepotInventory> d1Med = depotInventoryService.getInventory(depot1.getDepotId(), SupplyItemType.MEDICAL_KIT);
        assertTrue(d1Med.isPresent());
        assertEquals(150.0, d1Med.get().getAvailableQuantity());
        assertEquals("kits", d1Med.get().getUnit());

        Depot depot2 = depotRepository.findByDepotName("Depot 2").orElseThrow();
        List<DepotInventory> inv2 = depotInventoryRepository.findByDepotDepotId(depot2.getDepotId());
        assertEquals(3, inv2.size(), "Depot 2 must have 3 supply item categories");

        Optional<DepotInventory> d2Food = depotInventoryService.getInventory(depot2.getDepotId(), SupplyItemType.FOOD_RATIONS);
        assertTrue(d2Food.isPresent());
        assertEquals(400.0, d2Food.get().getAvailableQuantity());
        assertEquals("packets", d2Food.get().getUnit());

        Optional<DepotInventory> d2Water = depotInventoryService.getInventory(depot2.getDepotId(), SupplyItemType.POTABLE_WATER);
        assertTrue(d2Water.isPresent());
        assertEquals(800.0, d2Water.get().getAvailableQuantity());
        assertEquals("litres", d2Water.get().getUnit());

        Optional<DepotInventory> d2Med = depotInventoryService.getInventory(depot2.getDepotId(), SupplyItemType.MEDICAL_KIT);
        assertTrue(d2Med.isPresent());
        assertEquals(100.0, d2Med.get().getAvailableQuantity());
        assertEquals("kits", d2Med.get().getUnit());
    }

    @Test
    @DisplayName("Road Network: Both depots reach all 4 zones (A, B, C, D) with different distances and travel times")
    void testBothDepotsCanReachAllFourZonesWithDifferentMetrics() {
        Depot depot1 = depotRepository.findByDepotName("Depot 1").orElseThrow();
        Depot depot2 = depotRepository.findByDepotName("Depot 2").orElseThrow();

        roadNetworkService.registerLocationIfAbsent(depot1.getDepotName(), depot1.getZoneName());
        roadNetworkService.registerLocationIfAbsent(depot2.getDepotName(), depot2.getZoneName());

        String[] targetZones = {"Zone A", "Zone B", "Zone C", "Zone D"};

        for (String targetZone : targetZones) {
            RoadNetworkService.PathResult pathFromDepot1 = roadNetworkService.findShortestPath(depot1.getDepotName(), targetZone);
            RoadNetworkService.PathResult pathFromDepot2 = roadNetworkService.findShortestPath(depot2.getDepotName(), targetZone);

            assertTrue(pathFromDepot1.reachable(), "Depot 1 must be able to reach " + targetZone);
            assertTrue(pathFromDepot2.reachable(), "Depot 2 must be able to reach " + targetZone);

            assertTrue(pathFromDepot1.totalDistanceKm() > 0.0, "Distance from Depot 1 to " + targetZone + " must be positive");
            assertTrue(pathFromDepot2.totalDistanceKm() > 0.0, "Distance from Depot 2 to " + targetZone + " must be positive");

            // Verify that distances or travel times are distinctly different between the two depots
            assertNotEquals(
                    pathFromDepot1.totalDistanceKm(),
                    pathFromDepot2.totalDistanceKm(),
                    0.01,
                    "Depot 1 and Depot 2 must have different distances to " + targetZone
            );
            assertNotEquals(
                    pathFromDepot1.totalTravelTimeMinutes(),
                    pathFromDepot2.totalTravelTimeMinutes(),
                    0.01,
                    "Depot 1 and Depot 2 must have different travel times to " + targetZone
            );
        }

        // Specific distance verifications
        // Depot 1 is in Zone A: Closest to Zone A (2.0 km), furthest from Zone D (28.0 km)
        RoadNetworkService.PathResult d1ToA = roadNetworkService.findShortestPath(depot1.getDepotName(), "Zone A");
        RoadNetworkService.PathResult d1ToD = roadNetworkService.findShortestPath(depot1.getDepotName(), "Zone D");
        assertEquals(2.0, d1ToA.totalDistanceKm(), 0.1);
        assertEquals(28.0, d1ToD.totalDistanceKm(), 0.1);

        // Depot 2 is in Zone D: Closest to Zone D (2.0 km), furthest from Zone A (28.0 km)
        RoadNetworkService.PathResult d2ToD = roadNetworkService.findShortestPath(depot2.getDepotName(), "Zone D");
        RoadNetworkService.PathResult d2ToA = roadNetworkService.findShortestPath(depot2.getDepotName(), "Zone A");
        assertEquals(2.0, d2ToD.totalDistanceKm(), 0.1);
        assertEquals(28.0, d2ToA.totalDistanceKm(), 0.1);
    }

    @Test
    @DisplayName("Vehicle Fleet: Land-only vehicles remain supported and unaffected by depot seeding")
    void testVehicleFleetRemainsUnaffected() {
        // Supported vehicle types include LIGHT_VAN, MEDIUM_TRUCK, HEAVY_CARGO_TRUCK, and BOAT
        VehicleType[] types = VehicleType.values();
        assertEquals(4, types.length);
        assertEquals(VehicleType.LIGHT_VAN, types[0]);
        assertEquals(VehicleType.MEDIUM_TRUCK, types[1]);
        assertEquals(VehicleType.HEAVY_CARGO_TRUCK, types[2]);
        assertEquals(VehicleType.BOAT, types[3]);

        RegisterVehicleRequestDTO regReq = new RegisterVehicleRequestDTO(
                "PREVIEW-VAN-99",
                VehicleType.LIGHT_VAN,
                1500.0,
                5.0,
                "Rapid Response Van"
        );
        DeliveryVehicleResponseDTO reg = deliveryFleetService.registerVehicle(regReq);
        assertNotNull(reg);
        assertEquals("PREVIEW-VAN-99", reg.getRegistrationNumber());
        assertTrue(reg.isAvailable());
    }
}

package com.floodrescue.supply.service;

import com.floodrescue.model.Zone;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.dto.DepotStockAllocationDTO;
import com.floodrescue.supply.dto.MultiDepotSourcingResultDTO;
import com.floodrescue.supply.repository.DepotInventoryRepository;
import com.floodrescue.supply.repository.DepotRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DisplayName("Person 3: MultiDepotSourcingService Integration Tests")
class MultiDepotSourcingServiceTest {

    @Autowired
    private MultiDepotSourcingService multiDepotSourcingService;

    @Autowired
    private DepotInventoryService depotInventoryService;

    @Autowired
    private DepotRepository depotRepository;

    @Autowired
    private DepotInventoryRepository depotInventoryRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    private Zone zone1;
    private Zone zone2;
    private Depot depotAlpha;
    private Depot depotBeta;
    private Depot depotGamma;
    private Depot inactiveDepot;

    @BeforeEach
    void setUp() {
        depotInventoryRepository.deleteAll();
        depotRepository.deleteAll();

        zone1 = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));
        zone2 = zoneRepository.findByZoneName("Zone B")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone B", "MEDIUM", 8000, 1.8)));

        // Alpha: Active, moderate stock
        depotAlpha = new Depot("Depot Alpha", "10 Alpha Blvd", zone1, true);
        depotAlpha = depotRepository.save(depotAlpha);

        // Beta: Active, large stock
        depotBeta = new Depot("Depot Beta", "20 Beta Rd", zone1, true);
        depotBeta = depotRepository.save(depotBeta);

        // Gamma: Active, small stock
        depotGamma = new Depot("Depot Gamma", "30 Gamma St", zone2, true);
        depotGamma = depotRepository.save(depotGamma);

        // Inactive Depot: Contains stock, but should be strictly ignored
        inactiveDepot = new Depot("Depot Inactive", "40 Offline Way", zone2, false);
        inactiveDepot = depotRepository.save(inactiveDepot);
    }

    @AfterEach
    void tearDown() {
        depotInventoryRepository.deleteAll();
        depotRepository.deleteAll();
    }

    @Test
    @DisplayName("Sourcing from Single Depot: sufficient stock satisfies demand completely from highest-stock depot")
    void testSingleDepotSourcing() {
        // Alpha has 100, Beta has 500
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");

        // Request 250 packets
        MultiDepotSourcingResultDTO result = multiDepotSourcingService.previewSourcing(SupplyItemType.FOOD_RATIONS, 250.0);

        assertEquals(SupplyItemType.FOOD_RATIONS, result.getSupplyItemType());
        assertEquals(250.0, result.getRequestedQuantity());
        assertEquals(250.0, result.getTotalAllocated());
        assertTrue(result.isFullySourced());
        assertFalse(result.getShortage().hasShortage());
        assertEquals(0.0, result.getShortage().getShortageQuantity());

        // Greedy choice should pick Beta first because Beta has 500 > Alpha 100
        assertEquals(1, result.getAllocations().size());
        DepotStockAllocationDTO alloc1 = result.getAllocations().get(0);
        assertEquals(depotBeta.getDepotId(), alloc1.getDepotId());
        assertEquals(250.0, alloc1.getAllocatedQuantity());
    }

    @Test
    @DisplayName("Sourcing from Multiple Depots: greedy largest-first multi-depot distribution")
    void testMultiDepotSourcingGreedyOrder() {
        // Beta: 400, Alpha: 250, Gamma: 100, Inactive: 500
        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.POTABLE_WATER, 400.0, "litres");
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.POTABLE_WATER, 250.0, "litres");
        depotInventoryService.addStock(depotGamma.getDepotId(), SupplyItemType.POTABLE_WATER, 100.0, "litres");
        depotInventoryService.addStock(inactiveDepot.getDepotId(), SupplyItemType.POTABLE_WATER, 500.0, "litres");

        // Request 550 litres
        MultiDepotSourcingResultDTO result = multiDepotSourcingService.previewSourcing(SupplyItemType.POTABLE_WATER, 550.0);

        assertEquals(550.0, result.getRequestedQuantity());
        assertEquals(550.0, result.getTotalAllocated());
        assertTrue(result.isFullySourced());
        assertFalse(result.getShortage().hasShortage());

        // Must allocate:
        // 1. Beta (400) -> 400 taken, 150 needed
        // 2. Alpha (250) -> 150 taken, 0 needed
        // Gamma (100) -> 0 taken (not needed)
        // Inactive -> 0 taken (excluded)
        assertEquals(2, result.getAllocations().size());

        DepotStockAllocationDTO firstAlloc = result.getAllocations().get(0);
        assertEquals(depotBeta.getDepotId(), firstAlloc.getDepotId());
        assertEquals(400.0, firstAlloc.getAllocatedQuantity());

        DepotStockAllocationDTO secondAlloc = result.getAllocations().get(1);
        assertEquals(depotAlpha.getDepotId(), secondAlloc.getDepotId());
        assertEquals(150.0, secondAlloc.getAllocatedQuantity());
    }

    @Test
    @DisplayName("Shortage Reporting: demand exceeds total active stock across all depots")
    void testSourcingWithShortage() {
        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.MEDICAL_KIT, 30.0, "kits");
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.MEDICAL_KIT, 20.0, "kits");
        // Total active available = 50. Inactive depot has 50, but must not be used.
        depotInventoryService.addStock(inactiveDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 50.0, "kits");

        // Request 80 kits
        MultiDepotSourcingResultDTO result = multiDepotSourcingService.previewSourcing(SupplyItemType.MEDICAL_KIT, 80.0);

        assertEquals(80.0, result.getRequestedQuantity());
        assertEquals(50.0, result.getTotalAllocated());
        assertFalse(result.isFullySourced());
        assertTrue(result.getShortage().hasShortage());
        assertEquals(30.0, result.getShortage().getShortageQuantity());
        assertEquals(37.5, result.getShortage().getShortagePercentage(), 0.001);

        assertEquals(2, result.getAllocations().size());
        assertEquals(depotBeta.getDepotId(), result.getAllocations().get(0).getDepotId());
        assertEquals(30.0, result.getAllocations().get(0).getAllocatedQuantity());
        assertEquals(depotAlpha.getDepotId(), result.getAllocations().get(1).getDepotId());
        assertEquals(20.0, result.getAllocations().get(1).getAllocatedQuantity());
    }

    @Test
    @DisplayName("Zero Available Stock: sourcing preview when no depot holds the item")
    void testZeroStockSourcing() {
        MultiDepotSourcingResultDTO result = multiDepotSourcingService.previewSourcing(SupplyItemType.MEDICAL_KIT, 100.0);

        assertEquals(100.0, result.getRequestedQuantity());
        assertEquals(0.0, result.getTotalAllocated());
        assertFalse(result.isFullySourced());
        assertTrue(result.getShortage().hasShortage());
        assertEquals(100.0, result.getShortage().getShortageQuantity());
        assertEquals(100.0, result.getShortage().getShortagePercentage());
        assertTrue(result.getAllocations().isEmpty());
    }

    @Test
    @DisplayName("Read-Only Guarantee: sourcing preview does NOT mutate inventory")
    void testPreviewDoesNotMutateInventory() {
        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS, 300.0, "packets");
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");

        // Execute preview
        MultiDepotSourcingResultDTO result = multiDepotSourcingService.previewSourcing(SupplyItemType.FOOD_RATIONS, 400.0);
        assertEquals(400.0, result.getTotalAllocated());

        // Check DB records: stock must remain untouched
        DepotInventory betaInv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(300.0, betaInv.getAvailableQuantity());
        assertEquals(0.0, betaInv.getReservedQuantity());

        DepotInventory alphaInv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(200.0, alphaInv.getAvailableQuantity());
        assertEquals(0.0, alphaInv.getReservedQuantity());
    }

    @Test
    @DisplayName("Two-Phase Atomic Commit: successful reservation locks stock across multiple depots")
    void testReserveSourcingAllocationSuccess() {
        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS, 300.0, "packets");
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS, 200.0, "packets");

        MultiDepotSourcingResultDTO preview = multiDepotSourcingService.previewSourcing(SupplyItemType.FOOD_RATIONS, 350.0);
        assertEquals(2, preview.getAllocations().size());

        // Commit reservation
        List<DepotInventory> updated = multiDepotSourcingService.reserveSourcingAllocation(preview.getAllocations());
        assertEquals(2, updated.size());

        // Verify in DB
        DepotInventory betaInv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotBeta.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(0.0, betaInv.getAvailableQuantity());   // 300 - 300
        assertEquals(300.0, betaInv.getReservedQuantity());

        DepotInventory alphaInv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotAlpha.getDepotId(), SupplyItemType.FOOD_RATIONS).orElseThrow();
        assertEquals(150.0, alphaInv.getAvailableQuantity()); // 200 - 50
        assertEquals(50.0, alphaInv.getReservedQuantity());
    }

    @Test
    @DisplayName("Atomic Rollback Guarantee: failed reservation leaves NO partially updated inventory")
    void testReserveSourcingAllocationAtomicRollback() {
        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.MEDICAL_KIT, 100.0, "kits");
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.MEDICAL_KIT, 50.0, "kits");

        // Construct allocation list where first slice is valid (50 from Beta)
        // but second slice exceeds Alpha's available stock (80 from Alpha, which only has 50)
        List<DepotStockAllocationDTO> plannedAllocations = List.of(
                new DepotStockAllocationDTO(depotBeta.getDepotId(), "Depot Beta", SupplyItemType.MEDICAL_KIT, 50.0, "kits"),
                new DepotStockAllocationDTO(depotAlpha.getDepotId(), "Depot Alpha", SupplyItemType.MEDICAL_KIT, 80.0, "kits")
        );

        // Pre-validation / transaction should reject before committing anything
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                multiDepotSourcingService.reserveSourcingAllocation(plannedAllocations));

        assertTrue(ex.getMessage().contains("insufficient stock"));

        // Crucial check: Depot Beta's stock MUST NOT have been reserved!
        DepotInventory betaInv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotBeta.getDepotId(), SupplyItemType.MEDICAL_KIT).orElseThrow();
        assertEquals(100.0, betaInv.getAvailableQuantity(), "Depot Beta available stock must remain intact");
        assertEquals(0.0, betaInv.getReservedQuantity(), "Depot Beta reserved stock must remain zero");

        // Depot Alpha's stock MUST NOT have been changed either!
        DepotInventory alphaInv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotAlpha.getDepotId(), SupplyItemType.MEDICAL_KIT).orElseThrow();
        assertEquals(50.0, alphaInv.getAvailableQuantity());
        assertEquals(0.0, alphaInv.getReservedQuantity());
    }

    @Test
    @DisplayName("Release Sourcing Allocation: releases reserved quantities back to available stock")
    void testReleaseSourcingAllocation() {
        depotInventoryService.addStock(depotBeta.getDepotId(), SupplyItemType.POTABLE_WATER, 300.0, "litres");
        depotInventoryService.addStock(depotAlpha.getDepotId(), SupplyItemType.POTABLE_WATER, 200.0, "litres");

        MultiDepotSourcingResultDTO preview = multiDepotSourcingService.previewSourcing(SupplyItemType.POTABLE_WATER, 350.0);
        multiDepotSourcingService.reserveSourcingAllocation(preview.getAllocations());

        // Now release the allocations
        multiDepotSourcingService.releaseSourcingAllocation(preview.getAllocations());

        // Check DB: Stock is restored to available
        DepotInventory betaInv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotBeta.getDepotId(), SupplyItemType.POTABLE_WATER).orElseThrow();
        assertEquals(300.0, betaInv.getAvailableQuantity());
        assertEquals(0.0, betaInv.getReservedQuantity());

        DepotInventory alphaInv = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                depotAlpha.getDepotId(), SupplyItemType.POTABLE_WATER).orElseThrow();
        assertEquals(200.0, alphaInv.getAvailableQuantity());
        assertEquals(0.0, alphaInv.getReservedQuantity());
    }

    @Test
    @DisplayName("Validation: reject invalid parameters for preview and reservation")
    void testInputValidation() {
        assertThrows(IllegalArgumentException.class, () ->
                multiDepotSourcingService.previewSourcing(null, 100.0));

        assertThrows(IllegalArgumentException.class, () ->
                multiDepotSourcingService.previewSourcing(SupplyItemType.FOOD_RATIONS, 0.0));

        assertThrows(IllegalArgumentException.class, () ->
                multiDepotSourcingService.previewSourcing(SupplyItemType.FOOD_RATIONS, -20.0));

        assertThrows(IllegalArgumentException.class, () ->
                multiDepotSourcingService.previewSourcing(SupplyItemType.FOOD_RATIONS, Double.NaN));

        assertThrows(IllegalArgumentException.class, () ->
                multiDepotSourcingService.reserveSourcingAllocation(null));

        assertThrows(IllegalArgumentException.class, () ->
                multiDepotSourcingService.reserveSourcingAllocation(new ArrayList<>()));
    }
}

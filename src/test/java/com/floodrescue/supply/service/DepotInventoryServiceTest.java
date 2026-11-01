package com.floodrescue.supply.service;

import com.floodrescue.model.Zone;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.repository.DepotInventoryRepository;
import com.floodrescue.supply.repository.DepotRepository;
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
@DisplayName("Person 3: DepotInventoryService Integration Tests")
class DepotInventoryServiceTest {

    @Autowired
    private DepotInventoryService depotInventoryService;

    @Autowired
    private DepotRepository depotRepository;

    @Autowired
    private DepotInventoryRepository depotInventoryRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    private Zone testZone;
    private Depot activeDepot;
    private Depot inactiveDepot;

    @BeforeEach
    void setUp() {
        depotInventoryRepository.deleteAll();
        depotRepository.deleteAll();

        testZone = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));

        activeDepot = new Depot("Central Logistics Depot", "100 Warehouse Way", testZone, true);
        activeDepot = depotRepository.save(activeDepot);

        inactiveDepot = new Depot("Old Harbor Depot", "200 Dockside Rd", testZone, false);
        inactiveDepot = depotRepository.save(inactiveDepot);
    }

    @AfterEach
    void tearDown() {
        depotInventoryRepository.deleteAll();
        depotRepository.deleteAll();
    }

    @Test
    @DisplayName("Active Depots: retrieve only active depots")
    void testGetActiveDepots() {
        List<Depot> activeDepots = depotInventoryService.getActiveDepots();
        assertEquals(1, activeDepots.size());
        assertEquals("Central Logistics Depot", activeDepots.get(0).getDepotName());
        assertTrue(activeDepots.get(0).isActive());
    }

    @Test
    @DisplayName("Depot Lookup: find depot by ID")
    void testGetDepotById() {
        Optional<Depot> found = depotInventoryService.getDepotById(activeDepot.getDepotId());
        assertTrue(found.isPresent());
        assertEquals("Central Logistics Depot", found.get().getDepotName());

        Optional<Depot> notFound = depotInventoryService.getDepotById(99999L);
        assertFalse(notFound.isPresent());

        assertFalse(depotInventoryService.getDepotById(null).isPresent());
    }

    @Test
    @DisplayName("Add Stock: initialize new inventory record when item does not exist")
    void testAddStockInitial() {
        DepotInventory inv = depotInventoryService.addStock(
                activeDepot.getDepotId(), SupplyItemType.FOOD_RATIONS, 500.0, "packets");

        assertNotNull(inv.getInventoryId());
        assertEquals(500.0, inv.getAvailableQuantity());
        assertEquals(0.0, inv.getReservedQuantity());
        assertEquals("packets", inv.getUnit());
        assertEquals(SupplyItemType.FOOD_RATIONS, inv.getSupplyItemType());
        assertEquals(activeDepot.getDepotId(), inv.getDepot().getDepotId());

        // Verify persisted state
        Optional<DepotInventory> persisted = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                activeDepot.getDepotId(), SupplyItemType.FOOD_RATIONS);
        assertTrue(persisted.isPresent());
        assertEquals(500.0, persisted.get().getAvailableQuantity());
    }

    @Test
    @DisplayName("Add Stock: restock existing inventory increases available quantity")
    void testAddStockRestockExisting() {
        depotInventoryService.addStock(
                activeDepot.getDepotId(), SupplyItemType.POTABLE_WATER, 300.0, "litres");

        DepotInventory restocked = depotInventoryService.addStock(
                activeDepot.getDepotId(), SupplyItemType.POTABLE_WATER, 200.0, "litres");

        assertEquals(500.0, restocked.getAvailableQuantity());
        assertEquals(0.0, restocked.getReservedQuantity());

        // Verify database reflects the updated balance
        DepotInventory inDb = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                activeDepot.getDepotId(), SupplyItemType.POTABLE_WATER).orElseThrow();
        assertEquals(500.0, inDb.getAvailableQuantity());
    }

    @Test
    @DisplayName("Add Stock: reject invalid quantities and missing depot")
    void testAddStockValidation() {
        assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.addStock(activeDepot.getDepotId(), SupplyItemType.FOOD_RATIONS, 0.0, "packets"));

        assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.addStock(activeDepot.getDepotId(), SupplyItemType.FOOD_RATIONS, -50.0, "packets"));

        assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.addStock(activeDepot.getDepotId(), SupplyItemType.FOOD_RATIONS, Double.NaN, "packets"));

        assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.addStock(null, SupplyItemType.FOOD_RATIONS, 100.0, "packets"));

        assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.addStock(activeDepot.getDepotId(), null, 100.0, "packets"));

        assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.addStock(99999L, SupplyItemType.FOOD_RATIONS, 100.0, "packets"));
    }

    @Test
    @DisplayName("Query Inventory: retrieve inventory by depot ID and across depots by item type")
    void testQueryInventory() {
        depotInventoryService.addStock(activeDepot.getDepotId(), SupplyItemType.FOOD_RATIONS, 400.0, "packets");
        depotInventoryService.addStock(activeDepot.getDepotId(), SupplyItemType.POTABLE_WATER, 800.0, "litres");
        depotInventoryService.addStock(inactiveDepot.getDepotId(), SupplyItemType.FOOD_RATIONS, 150.0, "packets");

        List<DepotInventory> activeDepotItems = depotInventoryService.getInventoryByDepotId(activeDepot.getDepotId());
        assertEquals(2, activeDepotItems.size());

        List<DepotInventory> foodAcrossDepots = depotInventoryService.getStockByItemType(SupplyItemType.FOOD_RATIONS);
        assertEquals(2, foodAcrossDepots.size());

        Optional<DepotInventory> specificItem = depotInventoryService.getInventory(
                activeDepot.getDepotId(), SupplyItemType.POTABLE_WATER);
        assertTrue(specificItem.isPresent());
        assertEquals(800.0, specificItem.get().getAvailableQuantity());
    }

    @Test
    @DisplayName("Reserve Stock: successful reservation moves stock from available to reserved")
    void testReserveStockSuccess() {
        depotInventoryService.addStock(activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 100.0, "kits");

        DepotInventory reserved = depotInventoryService.reserveStock(
                activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 40.0);

        assertEquals(60.0, reserved.getAvailableQuantity());
        assertEquals(40.0, reserved.getReservedQuantity());

        // Verify in DB
        DepotInventory inDb = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT).orElseThrow();
        assertEquals(60.0, inDb.getAvailableQuantity());
        assertEquals(40.0, inDb.getReservedQuantity());
    }

    @Test
    @DisplayName("Reserve Stock: reject over-reservation exceeding available stock")
    void testReserveStockExceedingAvailable() {
        depotInventoryService.addStock(activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 50.0, "kits");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                depotInventoryService.reserveStock(activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 50.1));

        assertTrue(ex.getMessage().contains("Insufficient available stock"));

        // Verify state is unchanged
        DepotInventory inDb = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT).orElseThrow();
        assertEquals(50.0, inDb.getAvailableQuantity());
        assertEquals(0.0, inDb.getReservedQuantity());
    }

    @Test
    @DisplayName("Reserve Stock: reject non-positive quantities and unrecorded items")
    void testReserveStockValidation() {
        depotInventoryService.addStock(activeDepot.getDepotId(), SupplyItemType.FOOD_RATIONS, 50.0, "packets");

        assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.reserveStock(activeDepot.getDepotId(), SupplyItemType.FOOD_RATIONS, 0.0));

        assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.reserveStock(activeDepot.getDepotId(), SupplyItemType.FOOD_RATIONS, -10.0));

        assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.reserveStock(activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 10.0));
    }

    @Test
    @DisplayName("Release Stock: releases reserved stock back to available stock")
    void testReleaseStockSuccess() {
        depotInventoryService.addStock(activeDepot.getDepotId(), SupplyItemType.POTABLE_WATER, 100.0, "litres");
        depotInventoryService.reserveStock(activeDepot.getDepotId(), SupplyItemType.POTABLE_WATER, 60.0);

        DepotInventory released = depotInventoryService.releaseStock(
                activeDepot.getDepotId(), SupplyItemType.POTABLE_WATER, 25.0);

        assertEquals(65.0, released.getAvailableQuantity());
        assertEquals(35.0, released.getReservedQuantity());

        // Verify in DB
        DepotInventory inDb = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                activeDepot.getDepotId(), SupplyItemType.POTABLE_WATER).orElseThrow();
        assertEquals(65.0, inDb.getAvailableQuantity());
        assertEquals(35.0, inDb.getReservedQuantity());
    }

    @Test
    @DisplayName("Release Stock: reject releasing more than currently reserved")
    void testReleaseStockExceedingReserved() {
        depotInventoryService.addStock(activeDepot.getDepotId(), SupplyItemType.POTABLE_WATER, 100.0, "litres");
        depotInventoryService.reserveStock(activeDepot.getDepotId(), SupplyItemType.POTABLE_WATER, 30.0);

        assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.releaseStock(activeDepot.getDepotId(), SupplyItemType.POTABLE_WATER, 35.0));

        // State remains unchanged
        DepotInventory inDb = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                activeDepot.getDepotId(), SupplyItemType.POTABLE_WATER).orElseThrow();
        assertEquals(70.0, inDb.getAvailableQuantity());
        assertEquals(30.0, inDb.getReservedQuantity());
    }

    @Test
    @DisplayName("Deduct Stock: deducts confirmed dropped stock from reserved balance")
    void testDeductStockSuccess() {
        depotInventoryService.addStock(activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 100.0, "kits");
        depotInventoryService.reserveStock(activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 40.0);

        DepotInventory deducted = depotInventoryService.deductStock(
                activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 40.0);

        assertEquals(60.0, deducted.getAvailableQuantity());
        assertEquals(0.0, deducted.getReservedQuantity());

        // Verify in DB
        DepotInventory inDb = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT).orElseThrow();
        assertEquals(60.0, inDb.getAvailableQuantity());
        assertEquals(0.0, inDb.getReservedQuantity());
    }

    @Test
    @DisplayName("Deduct Stock: reject deduction exceeding reserved quantity")
    void testDeductStockExceedingReserved() {
        depotInventoryService.addStock(activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 100.0, "kits");
        depotInventoryService.reserveStock(activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 30.0);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                depotInventoryService.deductStock(activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 35.0));

        assertTrue(ex.getMessage().contains("reserved stock is only 30.0"));

        // Verify reserved remains 30.0
        DepotInventory inDb = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT).orElseThrow();
        assertEquals(70.0, inDb.getAvailableQuantity());
        assertEquals(30.0, inDb.getReservedQuantity());
    }

    @Test
    @DisplayName("Deduct Stock: reject non-positive quantities")
    void testDeductStockValidation() {
        depotInventoryService.addStock(activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 50.0, "kits");
        depotInventoryService.reserveStock(activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 20.0);

        assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.deductStock(activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, 0.0));

        assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.deductStock(activeDepot.getDepotId(), SupplyItemType.MEDICAL_KIT, -5.0));
    }
}

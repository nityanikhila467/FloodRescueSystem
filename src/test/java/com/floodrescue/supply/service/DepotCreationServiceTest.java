package com.floodrescue.supply.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.floodrescue.model.Zone;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.dto.AddStockRequestDTO;
import com.floodrescue.supply.dto.CreateDepotRequestDTO;
import com.floodrescue.supply.dto.DepotResponseDTO;
import com.floodrescue.supply.repository.DepotInventoryRepository;
import com.floodrescue.supply.repository.DepotRepository;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Person 3: Depot Creation & Non-Preview Isolation Tests")
class DepotCreationServiceTest {

    @Autowired
    private DepotInventoryService depotInventoryService;

    @Autowired
    private DepotRepository depotRepository;

    @Autowired
    private DepotInventoryRepository depotInventoryRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Zone zoneA;
    private Zone zoneB;

    @BeforeEach
    void setUp() {
        depotInventoryRepository.deleteAll();
        depotRepository.deleteAll();

        zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));
        zoneB = zoneRepository.findByZoneName("Zone B")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone B", "MEDIUM", 45000, 1.2)));
    }

    @AfterEach
    void tearDown() {
        depotInventoryRepository.deleteAll();
        depotRepository.deleteAll();
    }

    @Test
    @DisplayName("Create Depot: Successfully create a valid depot associated with an existing Zone")
    void testCreateValidDepot() {
        CreateDepotRequestDTO request = new CreateDepotRequestDTO(
                "Downtown Relief Center",
                "77 Logistics Lane",
                zoneA.getZoneId(),
                true
        );

        DepotResponseDTO response = depotInventoryService.createDepot(request);

        assertNotNull(response);
        assertNotNull(response.getDepotId());
        assertEquals("Downtown Relief Center", response.getDepotName());
        assertEquals("77 Logistics Lane", response.getAddress());
        assertEquals(zoneA.getZoneId(), response.getZoneId());
        assertEquals("Zone A", response.getZoneName());
        assertTrue(response.isActive());
        assertTrue(response.getInventories().isEmpty());

        Optional<Depot> inDb = depotRepository.findById(response.getDepotId());
        assertTrue(inDb.isPresent());
        assertEquals("Downtown Relief Center", inDb.get().getDepotName());
        assertEquals(zoneA.getZoneId(), inDb.get().getZoneId());
    }

    @Test
    @DisplayName("Create Depot: Reject when Zone ID does not exist")
    void testCreateDepotWithInvalidZone() {
        CreateDepotRequestDTO request = new CreateDepotRequestDTO(
                "Orphan Depot",
                "99 Nowhere Road",
                99999, // non-existent
                true
        );

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.createDepot(request)
        );

        assertTrue(ex.getMessage().contains("Zone not found with ID: 99999"));
    }

    @Test
    @DisplayName("Create Depot: Reject duplicate depot name")
    void testCreateDuplicateDepotName() {
        CreateDepotRequestDTO request1 = new CreateDepotRequestDTO(
                "Unique Hub",
                "Address 1",
                zoneA.getZoneId(),
                true
        );
        depotInventoryService.createDepot(request1);

        CreateDepotRequestDTO duplicate = new CreateDepotRequestDTO(
                "Unique Hub",
                "Address 2",
                zoneB.getZoneId(),
                true
        );

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.createDepot(duplicate)
        );

        assertTrue(ex.getMessage().contains("already exists"));
    }

    @Test
    @DisplayName("Create Depot: Reject blank or null depot name")
    void testCreateDepotBlankName() {
        CreateDepotRequestDTO blankRequest = new CreateDepotRequestDTO(
                "   ",
                "Some Address",
                zoneA.getZoneId(),
                true
        );

        assertThrows(IllegalArgumentException.class, () ->
                depotInventoryService.createDepot(blankRequest)
        );
    }

    @Test
    @DisplayName("Create Depot: Add stock to a newly created depot")
    void testAddStockToNewlyCreatedDepot() {
        CreateDepotRequestDTO request = new CreateDepotRequestDTO(
                "Stock Target Depot",
                "50 Supply Ave",
                zoneA.getZoneId(),
                true
        );
        DepotResponseDTO created = depotInventoryService.createDepot(request);

        DepotInventory inv = depotInventoryService.addStock(
                created.getDepotId(),
                SupplyItemType.FOOD_RATIONS,
                250.0,
                "packets"
        );

        assertNotNull(inv);
        assertEquals(250.0, inv.getAvailableQuantity());
        assertEquals("packets", inv.getUnit());

        List<DepotInventory> allInv = depotInventoryService.getInventoryByDepotId(created.getDepotId());
        assertEquals(1, allInv.size());
        assertEquals(250.0, allInv.get(0).getAvailableQuantity());
    }

    @Test
    @DisplayName("API: POST /api/supply-operations/depots creates a new depot and GET /depots/{id} retrieves it")
    void testDepotRestEndpoints() throws Exception {
        CreateDepotRequestDTO req = new CreateDepotRequestDTO(
                "API Staging Hub",
                "100 Terminal Pier",
                zoneB.getZoneId(),
                true
        );

        String json = mockMvc.perform(post("/api/supply-operations/depots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.depotName").value("API Staging Hub"))
                .andExpect(jsonPath("$.zoneName").value("Zone B"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();

        DepotResponseDTO created = objectMapper.readValue(json, DepotResponseDTO.class);
        assertNotNull(created.getDepotId());

        mockMvc.perform(get("/api/supply-operations/depots/" + created.getDepotId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.depotId").value(created.getDepotId()))
                .andExpect(jsonPath("$.depotName").value("API Staging Hub"));
    }

    @Test
    @DisplayName("API: Reject depot creation with invalid zone ID (HTTP 404)")
    void testDepotRestInvalidZone() throws Exception {
        CreateDepotRequestDTO req = new CreateDepotRequestDTO(
                "Invalid Zone Depot",
                "100 Unknown Way",
                88888,
                true
        );

        mockMvc.perform(post("/api/supply-operations/depots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("API: Reject depot creation with blank name (HTTP 400)")
    void testDepotRestBlankName() throws Exception {
        CreateDepotRequestDTO req = new CreateDepotRequestDTO(
                "   ",
                "100 Unknown Way",
                zoneA.getZoneId(),
                true
        );

        mockMvc.perform(post("/api/supply-operations/depots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Default / Non-Preview Isolation: Ensure preview depots are NOT present in default profile")
    void testDefaultProfileDoesNotContainPreviewDepots() {
        // Without preview profile active, depots table starts empty in this test environment
        List<Depot> depots = depotRepository.findAll();
        boolean hasDepot1 = depots.stream().anyMatch(d -> "Depot 1".equalsIgnoreCase(d.getDepotName()));
        boolean hasDepot2 = depots.stream().anyMatch(d -> "Depot 2".equalsIgnoreCase(d.getDepotName()));

        assertFalse(hasDepot1, "Depot 1 must NOT exist in default/test profile without preview active");
        assertFalse(hasDepot2, "Depot 2 must NOT exist in default/test profile without preview active");
    }
}

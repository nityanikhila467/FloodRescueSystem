package com.floodrescue.rescue.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.RescueRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.AccessDifficulty;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.rescue.domain.enums.MissionStage;
import com.floodrescue.rescue.domain.enums.MissionStatus;
import com.floodrescue.rescue.gateway.ResourceGateway;
import com.floodrescue.rescue.gateway.ShelterGateway;
import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;
import com.floodrescue.rescue.service.DynamicReplanningService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Operations Map: SVG Waterway Graph, Active Missions & Interactive Edge Blocking")
class OperationsMapIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private HistoryRepository historyRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    @Autowired
    private ResourceGateway resourceGateway;

    @Autowired
    private ShelterGateway shelterGateway;

    @Autowired
    private DynamicReplanningService dynamicReplanningService;

    private Zone zoneA;
    private RescueRequest rescueRequest;

    @BeforeEach
    void setUp() {
        dynamicReplanningService.resetDynamicConditions();

        for (BoatResource b : resourceGateway.getAllBoats()) {
            b.setAvailable(true);
        }
        for (RescueTeamResource t : resourceGateway.getAllTeams()) {
            t.setAvailable(true);
        }

        zoneA = zoneRepository.findAll().stream()
                .filter(z -> "Zone A".equalsIgnoreCase(z.getZoneName()))
                .findFirst()
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 5000, 2.5)));

        RescueRequest req = new RescueRequest(12, AccessDifficulty.EASY, "River bank community extraction point");
        req.setZone(zoneA);
        req.setCorrelationId("CORR-MAP-TEST-001");
        req.setDescription("Submerged street sector near canal");
        req.setSeverity(Severity.HIGH);
        req.setStatus(RequestStatus.QUEUED);
        rescueRequest = emergencyRequestRepository.save(req);
    }

    @Test
    @DisplayName("Requirement 1 & 2: GET /map/data returns full waterway graph topology, sensible coordinates and distinct shapes")
    void testOperationsMapDataContainsWaterwayGraphAndSensibleCoordinates() throws Exception {
        mockMvc.perform(get("/api/rescue-operations/map/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes", hasSize(greaterThanOrEqualTo(10))))
                .andExpect(jsonPath("$.edges", hasSize(greaterThanOrEqualTo(15))))
                // Verify distinct shapes for different types (not colour alone)
                .andExpect(jsonPath("$.nodes[?(@.type == 'DEPOT')].shape", hasItem("SQUARE")))
                .andExpect(jsonPath("$.nodes[?(@.type == 'ZONE')].shape", hasItem("HEXAGON")))
                .andExpect(jsonPath("$.nodes[?(@.type == 'SHELTER')].shape", hasItem("SHIELD")))
                .andExpect(jsonPath("$.nodes[?(@.type == 'STAGING')].shape", hasItem("DIAMOND")))
                // Verify sensible coordinates exist for every node
                .andExpect(jsonPath("$.nodes[?(@.id == 'DEPOT_1')].x", hasItem(greaterThan(0))))
                .andExpect(jsonPath("$.nodes[?(@.id == 'DEPOT_1')].y", hasItem(greaterThan(0))))
                .andExpect(jsonPath("$.nodes[?(@.id == 'ZONE_1')].x", hasItem(greaterThan(0))))
                .andExpect(jsonPath("$.nodes[?(@.id == 'SHELTER-1')].x", hasItem(greaterThan(0))))
                // Verify canonical edges are present
                .andExpect(jsonPath("$.edges[?(@.edgeId == 'Z1-SH1')].distanceKm", hasItem(2.0)))
                .andExpect(jsonPath("$.edges[?(@.edgeId == 'Z1-SH1')].travelTimeMinutes", hasItem(6.0)))
                .andExpect(jsonPath("$.edges[?(@.edgeId == 'Z1-SH1')].blocked", hasItem(false)));
    }

    @Test
    @DisplayName("Requirement 3 & 8: Clicking edge to block triggers condition change, blocks active mission, proposes revised plan and writes audit")
    void testBlockEdgeThroughMapEndpointBlocksActiveMissionAndWritesAudit() throws Exception {
        // 1. Generate and approve a plan with start depot to deploy an active mission
        MvcResult genRes = mockMvc.perform(post("/api/rescue-operations/plans/generate/" + rescueRequest.getRequestId() + "?startNode=DEPOT_1"))
                .andExpect(status().isOk())
                .andReturn();
        String planId = objectMapper.readTree(genRes.getResponse().getContentAsString())
                .path("recommendedPlan").path("planId").asText();
        assertFalse(planId.isEmpty());

        mockMvc.perform(post("/api/rescue-operations/plans/" + planId + "/approve?actor=DISPATCHER_MAP"))
                .andExpect(status().isOk());

        // Confirm mission is active
        MvcResult misRes = mockMvc.perform(get("/api/rescue-operations/missions?requestId=" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andReturn();
        String missionId = objectMapper.readTree(misRes.getResponse().getContentAsString()).get(0).path("missionId").asText();

        // 2. Block the waterway corridor Z1-SH1 through the map endpoint
        mockMvc.perform(post("/api/rescue-operations/map/edges/Z1-SH1/block?actor=MAP_OPERATOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed", is(true)))
                .andExpect(jsonPath("$.eventType", is("ROUTE_BLOCKED")))
                .andExpect(jsonPath("$.blockedMissionIds", hasItem(missionId)));

        // 3. Verify map data reflects blockage, marked mission, and alternative path
        MvcResult mapRes = mockMvc.perform(get("/api/rescue-operations/map/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeBlockedEdges", hasItem("Z1-SH1")))
                .andExpect(jsonPath("$.edges[?(@.edgeId == 'Z1-SH1')].blocked", hasItem(true)))
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].blocked", hasItem(true)))
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].revisedPlanId", notNullValue()))
                .andReturn();

        String mapBody = mapRes.getResponse().getContentAsString();
        assertTrue(mapBody.contains("Z1-SH1"));

        // 4. Verify audit trail was recorded in HistoryRepository
        List<RequestEvent> auditEvents = historyRepository.findAll();
        boolean hasConditionAlert = auditEvents.stream()
                .anyMatch(e -> "CONDITION_CHANGE_EVENT".equals(e.getAction()) && e.getDetails() != null && e.getDetails().contains("Z1-SH1"));
        boolean hasMissionBlocked = auditEvents.stream()
                .anyMatch(e -> "MISSION_BLOCKED".equals(e.getAction()) && e.getDetails() != null && e.getDetails().contains(missionId));
        assertTrue(hasConditionAlert, "Audit log must contain CONDITION_CHANGE_EVENT for Z1-SH1");
        assertTrue(hasMissionBlocked, "Audit log must contain MISSION_BLOCKED for mission " + missionId);
    }

    @Test
    @DisplayName("Requirement 3 & 8: Unblocking an edge reopens the corridor and writes an audit entry")
    void testUnblockEdgeThroughMapEndpointClearsBlockageAndWritesAudit() throws Exception {
        // First block edge
        mockMvc.perform(post("/api/rescue-operations/map/edges/Z1-Z2/block?actor=MAP_OPERATOR"))
                .andExpect(status().isOk());

        assertTrue(dynamicReplanningService.getActiveBlockedEdges().contains("Z1-Z2"));

        // Now unblock edge through map endpoint
        mockMvc.perform(post("/api/rescue-operations/map/edges/Z1-Z2/unblock?actor=MAP_OPERATOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed", is(true)))
                .andExpect(jsonPath("$.eventType", is("ROUTE_UNBLOCKED")));

        // Verify activeBlockedEdges no longer contains Z1-Z2
        assertFalse(dynamicReplanningService.getActiveBlockedEdges().contains("Z1-Z2"),
                "Unblocked edge must be removed from activeBlockedEdges");

        // Verify map data reports edge as unblocked
        mockMvc.perform(get("/api/rescue-operations/map/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.edges[?(@.edgeId == 'Z1-Z2')].blocked", hasItem(false)));

        // Verify audit log has unblock entry
        List<RequestEvent> auditEvents = historyRepository.findAll();
        boolean hasUnblockAudit = auditEvents.stream()
                .anyMatch(e -> e.getDetails() != null && e.getDetails().contains("Z1-Z2") && e.getDetails().contains("unblocked"));
        assertTrue(hasUnblockAudit, "Audit log must contain record of unblocking corridor Z1-Z2");
    }

    @Test
    @DisplayName("Requirement 4 & 6: Active mission shows operator-selected start depot, highlighted route, and stage-dependent boat marker")
    void testActiveMissionRouteAndStageDependentMarkerPositions() throws Exception {
        // 1. Generate and approve plan from DEPOT_1
        MvcResult genRes = mockMvc.perform(post("/api/rescue-operations/plans/generate/" + rescueRequest.getRequestId() + "?startNode=DEPOT_1"))
                .andExpect(status().isOk())
                .andReturn();
        String planId = objectMapper.readTree(genRes.getResponse().getContentAsString())
                .path("recommendedPlan").path("planId").asText();

        mockMvc.perform(post("/api/rescue-operations/plans/" + planId + "/approve?actor=STAGE_DISPATCHER"))
                .andExpect(status().isOk());

        // Get mission ID
        MvcResult misRes = mockMvc.perform(get("/api/rescue-operations/missions?requestId=" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andReturn();
        String missionId = objectMapper.readTree(misRes.getResponse().getContentAsString()).get(0).path("missionId").asText();

        // 2. Query map data: check start depot and initial marker position (Staging at Depot 1)
        mockMvc.perform(get("/api/rescue-operations/map/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].startDepot", hasItem("Depot 1")))
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].stage", hasItem("PLAN_APPROVED")))
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].markerPosition.x", hasItem(90.0)))
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].markerPosition.y", hasItem(240.0)));

        // 3. Advance stage: DISPATCH -> marker moves halfway between Depot 1 (90, 240) and Zone A (270, 200) -> (180, 220)
        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=dispatch&actor=CHIEF"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/rescue-operations/map/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].stage", hasItem("DISPATCHED")))
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].markerPosition.x", hasItem(180.0)))
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].markerPosition.y", hasItem(220.0)));

        // 4. Advance stage: ARRIVE AT SCENE -> marker is at Zone A (270, 200)
        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=arrived&actor=CHIEF"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/rescue-operations/map/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].stage", hasItem("ARRIVED_AT_SCENE")))
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].markerPosition.x", hasItem(270.0)))
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].markerPosition.y", hasItem(200.0)));

        // 5. Advance stage: START EVACUATION -> marker moves halfway between Zone A (270, 200) and Shelter 1 (420, 60) -> (345, 130)
        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=start_evac&actor=CHIEF"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/rescue-operations/map/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].stage", hasItem("EVACUATION_STARTED")))
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].markerPosition.x", hasItem(345.0)))
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].markerPosition.y", hasItem(130.0)));

        // 6. Advance stage: ARRIVE AT SHELTER -> marker is at Shelter 1 (420, 60)
        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=arrived_shelter&actor=CHIEF"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/rescue-operations/map/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].stage", hasItem("ARRIVED_AT_SHELTER")))
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].markerPosition.x", hasItem(420.0)))
                .andExpect(jsonPath("$.activeMissions[?(@.missionId == '" + missionId + "')].markerPosition.y", hasItem(60.0)));
    }

    @Test
    @DisplayName("Requirement 5: Blocked active mission displays alternative path and approving revised plan resumes mission")
    void testBlockedMissionShowsAlternativePathAndCanBeApproved() throws Exception {
        // 1. Generate and deploy mission
        MvcResult genRes = mockMvc.perform(post("/api/rescue-operations/plans/generate/" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andReturn();
        String planId = objectMapper.readTree(genRes.getResponse().getContentAsString())
                .path("recommendedPlan").path("planId").asText();

        mockMvc.perform(post("/api/rescue-operations/plans/" + planId + "/approve?actor=DISPATCHER"))
                .andExpect(status().isOk());

        // 2. Block the corridor Z1-SH1
        mockMvc.perform(post("/api/rescue-operations/map/edges/Z1-SH1/block?actor=FIELD_SENSOR"))
                .andExpect(status().isOk());

        // 3. Map reports alternative route and revised plan ID
        MvcResult mapRes = mockMvc.perform(get("/api/rescue-operations/map/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeMissions[0].blocked", is(true)))
                .andExpect(jsonPath("$.activeMissions[0].revisedPlanId", notNullValue()))
                .andReturn();

        String revisedPlanId = objectMapper.readTree(mapRes.getResponse().getContentAsString())
                .path("activeMissions").get(0).path("revisedPlanId").asText();
        assertFalse(revisedPlanId.isEmpty());

        // 4. Operator clicks "Approve Revised Plan"
        mockMvc.perform(post("/api/rescue-operations/plans/" + revisedPlanId + "/approve-revised?actor=OPERATOR_CONFIRMED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("APPROVED")));

        // 5. Verify mission is resumed and no longer blocked
        mockMvc.perform(get("/api/rescue-operations/map/data"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeMissions[0].blocked", is(false)))
                .andExpect(jsonPath("$.activeMissions[0].status", is("IN_PROGRESS")));
    }
}

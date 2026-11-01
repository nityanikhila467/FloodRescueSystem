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
import com.floodrescue.rescue.dto.RecordTripRequestDTO;
import com.floodrescue.rescue.dto.SimulateConditionChangeRequestDTO;
import com.floodrescue.rescue.gateway.ResourceGateway;
import com.floodrescue.rescue.gateway.ShelterGateway;
import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RescueOperationsControllerTest {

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

    private Zone zoneA;
    private RescueRequest rescueRequest;

    @BeforeEach
    void setUp() {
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

        // Create a 28-person rescue request
        RescueRequest req = new RescueRequest(28, AccessDifficulty.DIFFICULT, "Strong current, floating debris, 1.8m water depth");
        req.setZone(zoneA);
        req.setCorrelationId("CORR-RESCUE-TEST-001");
        req.setDescription("Submerged residential cluster on River Road");
        req.setContactName("Citizen Jane");
        req.setContactPhone("555-0199");
        req.setImmediateDanger(true);
        req.setSeverity(Severity.CRITICAL);
        req.setStatus(RequestStatus.QUEUED);
        rescueRequest = emergencyRequestRepository.save(req);
    }

    @Test
    @DisplayName("GET /api/rescue-operations/requests returns tactical requests with active status")
    void testGetTacticalRequests() throws Exception {
        mockMvc.perform(get("/api/rescue-operations/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", isA(java.util.List.class)))
                .andExpect(jsonPath("$[?(@.requestId == " + rescueRequest.getRequestId() + ")]").exists());
    }

    @Test
    @DisplayName("GET /api/rescue-operations/assessments/{id} returns demographic details and 'Unknown' formatting")
    void testGetAssessmentWithUnknowns() throws Exception {
        mockMvc.perform(get("/api/rescue-operations/assessments/" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId", is(rescueRequest.getRequestId().intValue())))
                .andExpect(jsonPath("$.peopleToRescueDisplay", is("28")))
                .andExpect(jsonPath("$.waterDepthDisplay", notNullValue()))
                .andExpect(jsonPath("$.accessDifficultyDisplay", notNullValue()));
    }

    @Test
    @DisplayName("POST /api/rescue-operations/plans/generate/{id} generates optimal, alternative, and rejected plans")
    void testGeneratePlans() throws Exception {
        mockMvc.perform(post("/api/rescue-operations/plans/generate/" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId", is(rescueRequest.getRequestId().intValue())))
                .andExpect(jsonPath("$.feasible", is(true)))
                .andExpect(jsonPath("$.recommendedPlan", notNullValue()))
                .andExpect(jsonPath("$.recommendedPlan.boatName", containsString("[DEMO DATA]")))
                .andExpect(jsonPath("$.recommendedPlan.destinationShelterName", containsString("[DEMO DATA]")))
                .andExpect(jsonPath("$.rejectedPlans", notNullValue()));
    }

    @Test
    @DisplayName("Plan approval, mission stage progression, partial evacuation, and replanning for remaining people")
    void testFullRescueWorkflow() throws Exception {
        // 1. Generate plans for initial 28 people
        MvcResult genResult = mockMvc.perform(post("/api/rescue-operations/plans/generate/" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andReturn();

        String responseBody = genResult.getResponse().getContentAsString();
        String planId = objectMapper.readTree(responseBody).get("recommendedPlan").get("planId").asText();
        int initialTrips = objectMapper.readTree(responseBody).get("recommendedPlan").get("tripsNeeded").asInt();
        assertTrue(initialTrips >= 2, "28 people with boat capacity <= 14 requires at least 2 trips");
        assertNotNull(planId);

        // 2. Approve plan
        mockMvc.perform(post("/api/rescue-operations/plans/" + planId + "/approve?actor=TEST_COMMANDER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("APPROVED")))
                .andExpect(jsonPath("$.approvedBy", is("TEST_COMMANDER")));

        // Verify request transitioned to ASSIGNED
        EmergencyRequest updatedReq = emergencyRequestRepository.findById(rescueRequest.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.ASSIGNED, updatedReq.getStatus());

        // 3. Query active missions
        MvcResult missionsResult = mockMvc.perform(get("/api/rescue-operations/missions"))
                .andExpect(status().isOk())
                .andReturn();

        String missionsBody = missionsResult.getResponse().getContentAsString();
        assertTrue(missionsBody.contains(planId));

        // Find the mission created for this request
        String missionId = null;
        var arrayNode = objectMapper.readTree(missionsBody);
        for (var node : arrayNode) {
            if (node.get("requestId").asLong() == rescueRequest.getRequestId()) {
                missionId = node.get("missionId").asText();
                break;
            }
        }
        assertNotNull(missionId, "Mission for test request must exist");

        // 4. Progress stages: dispatch -> arrived -> evacuation started
        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=dispatch&actor=DISPATCHER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStage", is("DISPATCHED")));

        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=arrived&actor=CREW_CHIEF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStage", is("ARRIVED_AT_SCENE")));

        // Verify request transitioned to IN_PROGRESS upon arriving on scene
        updatedReq = emergencyRequestRepository.findById(rescueRequest.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.IN_PROGRESS, updatedReq.getStatus());

        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=start_evac&actor=CREW_CHIEF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStage", is("EVACUATION_STARTED")));

        // 5. Partial evacuation trip: 24 of 28 people delivered, 4 remaining!
        RecordTripRequestDTO trip1 = new RecordTripRequestDTO(
                1,
                24,
                24,
                "SHELTER-1",
                4,
                0,
                "Trip 1 successful: 24 evacuated, 4 remaining awaiting trip 2"
        );

        // Verify that recording a trip returns destinationShelterName instead of ID (Requirement 3)
        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/trips")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(trip1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.peopleDelivered", is(24)))
                .andExpect(jsonPath("$.peopleRemaining", is(4)))
                .andExpect(jsonPath("$.destinationShelterName", containsString("North Civic Arena")))
                .andExpect(jsonPath("$.outcomeType", is("PARTIAL_EVACUATION")));

        // 6. Arrive at shelter and confirm completion with 4 remaining
        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=arrived_shelter&actor=CREW_CHIEF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStage", is("ARRIVED_AT_SHELTER")));

        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=confirm_completion&actor=COMMANDER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStage", is("COMPLETION_CONFIRMED")));

        // Verify that because 4 people remain, the EmergencyRequest is NOT resolved, but remains IN_PROGRESS! (Requirement 1)
        updatedReq = emergencyRequestRepository.findById(rescueRequest.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.IN_PROGRESS, updatedReq.getStatus(),
                "Partial evacuation (24 of 28 delivered) must keep request IN_PROGRESS until 100% evacuated");

        // 7. Verify Requirement 2: After partial evacuation, Plan Rescue plans for the remaining 4 people only!
        mockMvc.perform(get("/api/rescue-operations/assessments/" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.peopleToRescueDisplay", is("4")));

        MvcResult replanResult = mockMvc.perform(post("/api/rescue-operations/plans/generate/" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andReturn();

        String replanBody = replanResult.getResponse().getContentAsString();
        String plan2Id = objectMapper.readTree(replanBody).get("recommendedPlan").get("planId").asText();
        int replanTrips = objectMapper.readTree(replanBody).get("recommendedPlan").get("tripsNeeded").asInt();
        assertEquals(1, replanTrips, "For 4 remaining people, a boat with capacity >= 6 should require exactly 1 trip");

        // 8. Approve the new plan: verify new mission links to the SAME request (Requirement 2)
        mockMvc.perform(post("/api/rescue-operations/plans/" + plan2Id + "/approve?actor=SECOND_COMMANDER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("APPROVED")));

        // EmergencyRequest remains IN_PROGRESS
        updatedReq = emergencyRequestRepository.findById(rescueRequest.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.IN_PROGRESS, updatedReq.getStatus());

        // Verify newly created mission links to the same requestId
        MvcResult allMissionsRes = mockMvc.perform(get("/api/rescue-operations/missions"))
                .andExpect(status().isOk())
                .andReturn();

        String allMissionsBody = allMissionsRes.getResponse().getContentAsString();
        assertTrue(allMissionsBody.contains(plan2Id), "New mission linking to plan2 must exist");

        var allNodes = objectMapper.readTree(allMissionsBody);
        boolean foundNewMissionLinkedToSameRequest = false;
        for (var n : allNodes) {
            if (plan2Id.equals(n.get("planId").asText()) && n.get("requestId").asLong() == rescueRequest.getRequestId()) {
                foundNewMissionLinkedToSameRequest = true;
                break;
            }
        }
        assertTrue(foundNewMissionLinkedToSameRequest, "New mission must link to the same request ID");
    }

    @Test
    @DisplayName("GET /api/rescue-operations/resources returns demo boats, teams, and shelters with [DEMO DATA] labels")
    void testGetResourcesDemoData() throws Exception {
        mockMvc.perform(get("/api/rescue-operations/resources"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.demoData", is(true)))
                .andExpect(jsonPath("$.boats[0].name", containsString("[DEMO DATA]")))
                .andExpect(jsonPath("$.teams[0].name", containsString("[DEMO DATA]")))
                .andExpect(jsonPath("$.shelters[0].name", containsString("[DEMO DATA]")));
    }

    @Test
    @DisplayName("Two-mission full evacuation resolves request through transition service and updates table DTO")
    void testTwoMissionFullEvacuationResolvesRequest() throws Exception {
        // Step 1: Request has 28 people, generate and approve plan 1
        MvcResult genResult = mockMvc.perform(post("/api/rescue-operations/plans/generate/" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andReturn();
        String plan1Id = objectMapper.readTree(genResult.getResponse().getContentAsString())
                .get("recommendedPlan").get("planId").asText();

        mockMvc.perform(post("/api/rescue-operations/plans/" + plan1Id + "/approve?actor=DISPATCHER_1"))
                .andExpect(status().isOk());

        // Find Mission 1
        MvcResult missions1Res = mockMvc.perform(get("/api/rescue-operations/missions"))
                .andExpect(status().isOk())
                .andReturn();
        String m1Body = missions1Res.getResponse().getContentAsString();
        String mission1Id = null;
        for (var n : objectMapper.readTree(m1Body)) {
            if (plan1Id.equals(n.get("planId").asText())) {
                mission1Id = n.get("missionId").asText();
                break;
            }
        }
        assertNotNull(mission1Id);

        // Progress Mission 1
        mockMvc.perform(post("/api/rescue-operations/missions/" + mission1Id + "/stage?action=dispatch&actor=DISPATCHER_1"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/rescue-operations/missions/" + mission1Id + "/stage?action=arrived&actor=CREW_1"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/rescue-operations/missions/" + mission1Id + "/stage?action=start_evac&actor=CREW_1"))
                .andExpect(status().isOk());

        // Trip 1: delivers 24, remaining 4
        RecordTripRequestDTO trip1 = new RecordTripRequestDTO(
                1, 24, 24, "SHELTER-1", 4, 0, "Mission 1 partial trip"
        );
        mockMvc.perform(post("/api/rescue-operations/missions/" + mission1Id + "/trips")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(trip1)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/rescue-operations/missions/" + mission1Id + "/stage?action=arrived_shelter&actor=CREW_1"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/rescue-operations/missions/" + mission1Id + "/stage?action=confirm_completion&actor=DISPATCHER_1"))
                .andExpect(status().isOk());

        // Verify request is STILL IN_PROGRESS after Mission 1
        EmergencyRequest reqAfterM1 = emergencyRequestRepository.findById(rescueRequest.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.IN_PROGRESS, reqAfterM1.getStatus());

        // Verify tactical requests endpoint exposes breakdown: original 28, delivered 24, remaining 4
        mockMvc.perform(get("/api/rescue-operations/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.requestId == " + rescueRequest.getRequestId() + ")].status", contains("IN_PROGRESS")))
                .andExpect(jsonPath("$[?(@.requestId == " + rescueRequest.getRequestId() + ")].originalPeople", contains(28)))
                .andExpect(jsonPath("$[?(@.requestId == " + rescueRequest.getRequestId() + ")].deliveredPeople", contains(24)))
                .andExpect(jsonPath("$[?(@.requestId == " + rescueRequest.getRequestId() + ")].remainingPeople", contains(4)));

        // Step 2: Re-plan for the remaining 4 people
        MvcResult replanRes = mockMvc.perform(post("/api/rescue-operations/plans/generate/" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andReturn();
        String plan2Id = objectMapper.readTree(replanRes.getResponse().getContentAsString())
                .get("recommendedPlan").get("planId").asText();

        mockMvc.perform(post("/api/rescue-operations/plans/" + plan2Id + "/approve?actor=DISPATCHER_2"))
                .andExpect(status().isOk());

        // Find Mission 2
        MvcResult missions2Res = mockMvc.perform(get("/api/rescue-operations/missions"))
                .andExpect(status().isOk())
                .andReturn();
        String m2Body = missions2Res.getResponse().getContentAsString();
        String mission2Id = null;
        for (var n : objectMapper.readTree(m2Body)) {
            if (plan2Id.equals(n.get("planId").asText())) {
                mission2Id = n.get("missionId").asText();
                break;
            }
        }
        assertNotNull(mission2Id);

        // Progress Mission 2
        mockMvc.perform(post("/api/rescue-operations/missions/" + mission2Id + "/stage?action=dispatch&actor=DISPATCHER_2"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/rescue-operations/missions/" + mission2Id + "/stage?action=arrived&actor=CREW_2"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/rescue-operations/missions/" + mission2Id + "/stage?action=start_evac&actor=CREW_2"))
                .andExpect(status().isOk());

        // Trip 2: delivers 4, remaining 0 (across missions, 24 + 4 = 28 delivered, leaving 0 remaining)
        RecordTripRequestDTO trip2 = new RecordTripRequestDTO(
                1, 4, 4, "SHELTER-1", 0, 0, "Mission 2 final trip"
        );
        mockMvc.perform(post("/api/rescue-operations/missions/" + mission2Id + "/trips")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(trip2)))
                .andExpect(status().isCreated());

        // Verify request transitioned to RESOLVED immediately upon recording the final trip!
        EmergencyRequest reqAfterTrip2 = emergencyRequestRepository.findById(rescueRequest.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.RESOLVED, reqAfterTrip2.getStatus(),
                "Recording a trip that leaves 0 remaining when all 28 people are delivered must immediately resolve the request");

        // Verify Request Explorer endpoint (/api/requests/{id}) shows RESOLVED
        mockMvc.perform(get("/api/requests/" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("RESOLVED")));

        mockMvc.perform(post("/api/rescue-operations/missions/" + mission2Id + "/stage?action=arrived_shelter&actor=CREW_2"))
                .andExpect(status().isOk());

        // Confirm completion of Mission 2!
        mockMvc.perform(post("/api/rescue-operations/missions/" + mission2Id + "/stage?action=confirm_completion&actor=DISPATCHER_2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("COMPLETED")));

        // Verify request remains RESOLVED
        EmergencyRequest reqAfterM2 = emergencyRequestRepository.findById(rescueRequest.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.RESOLVED, reqAfterM2.getStatus(),
                "After all 28 people are evacuated across both missions, request must stay RESOLVED");

        // Verify tactical requests endpoint exposes breakdown: original 28, delivered 28, remaining 0
        mockMvc.perform(get("/api/rescue-operations/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.requestId == " + rescueRequest.getRequestId() + ")].status", contains("RESOLVED")))
                .andExpect(jsonPath("$[?(@.requestId == " + rescueRequest.getRequestId() + ")].originalPeople", contains(28)))
                .andExpect(jsonPath("$[?(@.requestId == " + rescueRequest.getRequestId() + ")].deliveredPeople", contains(28)))
                .andExpect(jsonPath("$[?(@.requestId == " + rescueRequest.getRequestId() + ")].remainingPeople", contains(0)));

        // Verify audit trail recorded STATUS_CHANGE to RESOLVED (F13, F14)
        java.util.List<RequestEvent> auditEvents = historyRepository.findByRequestIdOrderByEventTimestampAsc(rescueRequest.getRequestId());
        boolean hasResolvedEvent = auditEvents.stream()
                .anyMatch(e -> "STATUS_CHANGE".equals(e.getAction()) && "RESOLVED".equals(e.getNewStatus()));
        assertTrue(hasResolvedEvent, "History audit log must contain STATUS_CHANGE to RESOLVED");
    }

    @Test
    @DisplayName("Phase 5 REST: POST /simulation/condition-change simulates route blocked and expires unapproved plan")
    void testSimulateConditionChangeRouteBlocked() throws Exception {
        // Generate plan for rescue request
        MvcResult genRes = mockMvc.perform(post("/api/rescue-operations/plans/generate/" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andReturn();
        String genBody = genRes.getResponse().getContentAsString();
        String planId = objectMapper.readTree(genBody).path("recommendedPlan").path("planId").asText();
        assertNotNull(planId);

        // Simulate Route Blocked event
        SimulateConditionChangeRequestDTO simReq = new SimulateConditionChangeRequestDTO(
                "EVT-REST-" + java.util.UUID.randomUUID(),
                "ROUTE_BLOCKED",
                "[DEMO DATA] FIELD_SENSORS",
                "Route edge Z1-SH1 blocked by high waters",
                rescueRequest.getRequestId(),
                null,
                null,
                "Z1-SH1"
        );

        mockMvc.perform(post("/api/rescue-operations/simulation/condition-change")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(simReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed", is(true)))
                .andExpect(jsonPath("$.duplicate", is(false)))
                .andExpect(jsonPath("$.expiredPlanIds", hasItem(planId)));
    }

    @Test
    @DisplayName("Phase 5 REST: Duplicate condition change event is detected and ignored")
    void testSimulateDuplicateConditionChange() throws Exception {
        String eventId = "EVT-REST-DUP-" + java.util.UUID.randomUUID();
        SimulateConditionChangeRequestDTO simReq = new SimulateConditionChangeRequestDTO(
                eventId,
                "ROUTE_BLOCKED",
                "[DEMO DATA] FIELD_SENSORS",
                "Tree obstruction on corridor",
                null,
                null,
                null,
                "Z2-SH2"
        );

        // First call
        mockMvc.perform(post("/api/rescue-operations/simulation/condition-change")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(simReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed", is(true)))
                .andExpect(jsonPath("$.duplicate", is(false)));

        // Second call with same eventId
        mockMvc.perform(post("/api/rescue-operations/simulation/condition-change")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(simReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed", is(false)))
                .andExpect(jsonPath("$.duplicate", is(true)))
                .andExpect(jsonPath("$.message", containsString("Duplicate condition event detected")));
    }

    @Test
    @DisplayName("Phase 5 REST: POST /simulation/reset clears dynamic conditions")
    void testResetSimulationEndpoint() throws Exception {
        mockMvc.perform(post("/api/rescue-operations/simulation/reset"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", containsString("reset successfully")));
    }

    @Test
    @DisplayName("Trip Form Guard: Recording trip to a closed or full shelter is rejected with 409 Conflict")
    void testRecordTripToClosedShelterFails() throws Exception {
        // 1. Generate and approve plan
        MvcResult genRes = mockMvc.perform(post("/api/rescue-operations/plans/generate/" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andReturn();
        String genBody = genRes.getResponse().getContentAsString();
        String planId = objectMapper.readTree(genBody).path("recommendedPlan").path("planId").asText();

        mockMvc.perform(post("/api/rescue-operations/plans/" + planId + "/approve?actor=COMMANDER"))
                .andExpect(status().isOk());

        // Get created mission ID
        MvcResult misRes = mockMvc.perform(get("/api/rescue-operations/missions"))
                .andExpect(status().isOk())
                .andReturn();
        String misBody = misRes.getResponse().getContentAsString();
        String missionId = objectMapper.readTree(misBody).get(0).path("missionId").asText();

        // 2. Mark SHELTER-1 closed (e.g. simulated condition)
        shelterGateway.getShelterById("SHELTER-1").ifPresent(s -> s.setOpen(false));

        try {
            // 3. Attempt to deliver evacuees to closed shelter
            RecordTripRequestDTO tripReq = new RecordTripRequestDTO(1, 10, 10, "SHELTER-1", 18, 0, "Delivery to closed shelter");

            mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/trips")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(tripReq)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error", containsString("is CLOSED or FULL")));
        } finally {
            // Restore shelter
            shelterGateway.getShelterById("SHELTER-1").ifPresent(s -> s.setOpen(true));
        }
    }

    @Test
    @DisplayName("Duplicate Mission Guard: Re-planning is rejected with 409 Conflict if request already has an active approved mission")
    void testDuplicateMissionGuardRejectsPlanningWhenMissionActive() throws Exception {
        // 1. Generate and approve a plan to deploy an active mission
        MvcResult genRes = mockMvc.perform(post("/api/rescue-operations/plans/generate/" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andReturn();
        String planId = objectMapper.readTree(genRes.getResponse().getContentAsString())
                .path("recommendedPlan").path("planId").asText();

        mockMvc.perform(post("/api/rescue-operations/plans/" + planId + "/approve?actor=DISPATCHER_GUARD"))
                .andExpect(status().isOk());

        // 2. Query missions to find the active mission ID
        MvcResult misRes = mockMvc.perform(get("/api/rescue-operations/missions?requestId=" + rescueRequest.getRequestId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andReturn();
        String missionId = objectMapper.readTree(misRes.getResponse().getContentAsString())
                .get(0).path("missionId").asText();
        assertNotNull(missionId);

        // 3. Attempting to generate plans while mission is active must be rejected with 409 CONFLICT
        mockMvc.perform(post("/api/rescue-operations/plans/generate/" + rescueRequest.getRequestId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", containsString("already has an active approved mission")))
                .andExpect(jsonPath("$.activeMissionId", is(missionId)));

        // 4. Progress and confirm completion of the mission
        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=dispatch&actor=DISPATCHER"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=arrived&actor=CREW"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=start_evac&actor=CREW"))
                .andExpect(status().isOk());

        RecordTripRequestDTO trip = new RecordTripRequestDTO(1, 28, 28, "SHELTER-1", 0, 0, "Full evacuation completed");
        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/trips")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(trip)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=arrived_shelter&actor=CREW"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/rescue-operations/missions/" + missionId + "/stage?action=confirm_completion&actor=COMMANDER"))
                .andExpect(status().isOk());

        // 5. Once the mission is completed, planning is no longer blocked by an active mission
        // (Even if 0 people remain, optimizer can run without 409 Conflict)
        mockMvc.perform(post("/api/rescue-operations/plans/generate/" + rescueRequest.getRequestId()))
                .andExpect(status().isOk());
    }
}

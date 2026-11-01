package com.floodrescue.controller;

import com.floodrescue.ml.SeverityPredictionResult;
import com.floodrescue.ml.SeverityPredictor;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.RequestType;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.priority.PriorityManager;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.repository.ZoneRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EmergencyRequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private HistoryRepository historyRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    @Autowired
    private PriorityManager priorityManager;

    @MockBean
    private SeverityPredictor severityPredictor;

    private Zone testZone;

    @BeforeEach
    void setUp() {
        testZone = zoneRepository.findAll().stream().findFirst().orElseGet(() -> {
            Zone z = new Zone("Request Controller Zone", "HIGH", 3500, 1.8);
            return zoneRepository.save(z);
        });
    }

    private FoodRequest createPersistedFoodRequest(String contact, String phone, RequestStatus status, Severity severity, boolean reviewRequired) {
        FoodRequest food = new FoodRequest();
        food.setZone(testZone);
        food.setPeopleAffected(4);
        food.setDescription("Food request for test");
        food.setContactName(contact);
        food.setContactPhone(phone);
        food.setFoodPacketsRequired(10);
        food.setHoursSinceLastMeal(8);
        food.setDietaryRestrictions("Standard");
        food.setStatus(status);
        food.setSeverity(severity);
        food.setReviewRequired(reviewRequired);
        return emergencyRequestRepository.save(food);
    }

    @Test
    @DisplayName("GET /api/requests: lists all requests and supports status and type filtering")
    void testGetRequestsWithFiltering() throws Exception {
        FoodRequest req1 = createPersistedFoodRequest("A", "111", RequestStatus.NEW, null, false);
        FoodRequest req2 = createPersistedFoodRequest("B", "222", RequestStatus.QUEUED, Severity.HIGH, false);

        // 1. List all
        mockMvc.perform(get("/api/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))));

        // 2. Filter by status=QUEUED
        mockMvc.perform(get("/api/requests").param("status", "QUEUED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.status == 'QUEUED')]", hasSize(greaterThanOrEqualTo(1))));

        // 3. Filter by type=FOOD
        mockMvc.perform(get("/api/requests").param("type", "FOOD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.requestType == 'FOOD')]", hasSize(greaterThanOrEqualTo(2))));

        // 4. Combined filter: status=QUEUED and type=FOOD
        mockMvc.perform(get("/api/requests")
                        .param("status", "QUEUED")
                        .param("type", "FOOD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.status == 'QUEUED' && @.requestType == 'FOOD')]", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("GET /api/requests/{id}: retrieves existing request without leaking contactName or contactPhone")
    void testGetRequestByIdAndVerifyPrivacy() throws Exception {
        FoodRequest request = createPersistedFoodRequest("Alice Citizen", "555-4321", RequestStatus.NEW, null, false);
        Long id = request.getRequestId();

        MvcResult result = mockMvc.perform(get("/api/requests/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId", is(id.intValue())))
                .andExpect(jsonPath("$.requestType", is("FOOD")))
                .andExpect(jsonPath("$.zoneName", is(testZone.getZoneName())))
                .andExpect(jsonPath("$.peopleAffected", is(4)))
                .andExpect(jsonPath("$.specificDetails", notNullValue()))
                .andReturn();

        // Privacy check: ensure contact info is not exposed
        String json = result.getResponse().getContentAsString();
        assertFalse(json.contains("Alice Citizen"), "Contact name must not be present in response");
        assertFalse(json.contains("555-4321"), "Contact phone must not be present in response");
    }

    @Test
    @DisplayName("GET /api/requests/{id}: missing ID returns 404 Not Found")
    void testGetNonExistentRequestReturns404() throws Exception {
        mockMvc.perform(get("/api/requests/{id}", 999999L))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /api/requests/{id}/assess: assesses valid NEW request and enqueues it")
    void testAssessSingleRequestReturns200() throws Exception {
        FoodRequest request = createPersistedFoodRequest("Bob", "123", RequestStatus.NEW, null, false);
        Long id = request.getRequestId();

        when(severityPredictor.predictSeverity(any())).thenReturn(
                SeverityPredictionResult.success(Severity.HIGH, 0.88, "stub-0.1.0"));

        mockMvc.perform(post("/api/requests/{id}/assess", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId", is(id.intValue())))
                .andExpect(jsonPath("$.status", is("QUEUED")))
                .andExpect(jsonPath("$.severity", is("HIGH")))
                .andExpect(jsonPath("$.reviewRequired", is(false)));
    }

    @Test
    @DisplayName("POST /api/requests/{id}/assess: active or terminal request returns 409 Conflict")
    void testAssessActiveRequestReturns409Conflict() throws Exception {
        FoodRequest request = createPersistedFoodRequest("Charlie", "456", RequestStatus.ASSIGNED, Severity.MEDIUM, false);
        Long id = request.getRequestId();

        mockMvc.perform(post("/api/requests/{id}/assess", id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.error", is("Conflict")));
    }

    @Test
    @DisplayName("GET /api/requests/{id}/history: returns chronological audit events starting with SUBMISSION")
    void testGetRequestHistoryReturnsChronologicalEvents() throws Exception {
        FoodRequest request = createPersistedFoodRequest("Dave", "789", RequestStatus.NEW, null, false);
        Long id = request.getRequestId();

        RequestEvent e1 = new RequestEvent(id, "SUBMISSION", null, "NEW", "CITIZEN_REPORTER", "Report submitted");
        RequestEvent e2 = new RequestEvent(id, "ASSESSMENT", "NEW", "ASSESSED", "ML_PREDICTOR", "Assessed HIGH");
        historyRepository.save(e1);
        historyRepository.save(e2);

        mockMvc.perform(get("/api/requests/{id}/history", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].action", is("SUBMISSION")))
                .andExpect(jsonPath("$[0].newStatus", is("NEW")))
                .andExpect(jsonPath("$[1].action", is("ASSESSMENT")))
                .andExpect(jsonPath("$[1].newStatus", is("ASSESSED")));
    }

    @Test
    @DisplayName("GET /api/requests/{id}/history: non-existent request ID returns 404 Not Found")
    void testGetHistoryForNonExistentRequestReturns404() throws Exception {
        mockMvc.perform(get("/api/requests/{id}/history", 888888L))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/requests/review: returns requests needing human operator review")
    void testGetReviewRequestsReturnsUnassessedAndFlagged() throws Exception {
        FoodRequest unassessed = createPersistedFoodRequest("Eve", "111", RequestStatus.NEW, null, false);
        FoodRequest flagged = createPersistedFoodRequest("Frank", "222", RequestStatus.NEW, null, true);

        mockMvc.perform(get("/api/requests/review"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))));
    }

    @Test
    @DisplayName("POST /api/requests/{id}/override-severity: successfully overrides severity and saves audit details")
    void testOverrideSeverityEndpointSuccess() throws Exception {
        FoodRequest req = createPersistedFoodRequest("Grace", "333", RequestStatus.QUEUED, Severity.LOW, false);
        Long id = req.getRequestId();

        String jsonBody = """
                {
                    "severity": "CRITICAL",
                    "reason": "Water surged past levee into residential basement",
                    "officerName": "Captain Miller"
                }
                """;

        mockMvc.perform(post("/api/requests/{id}/override-severity", id)
                        .contentType("application/json")
                        .content(jsonBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.severity", is("CRITICAL")))
                .andExpect(jsonPath("$.overrideReason", is("Water surged past levee into residential basement")))
                .andExpect(jsonPath("$.reviewedBy", is("Captain Miller")))
                .andExpect(jsonPath("$.officerReviewed", is(true)));
    }

    @Test
    @DisplayName("POST /api/requests/{id}/override-severity: rejects blank or missing override reason with 400 Bad Request")
    void testOverrideSeverityEndpointRejectsBlankReason() throws Exception {
        FoodRequest req = createPersistedFoodRequest("Henry", "444", RequestStatus.QUEUED, Severity.LOW, false);
        Long id = req.getRequestId();

        String blankReasonBody = """
                {
                    "severity": "HIGH",
                    "reason": "   ",
                    "officerName": "Officer Davis"
                }
                """;

        mockMvc.perform(post("/api/requests/{id}/override-severity", id)
                        .contentType("application/json")
                        .content(blankReasonBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/requests/{id}/accept-severity: successfully accepts ML severity and marks reviewed")
    void testAcceptSeverityEndpointSuccess() throws Exception {
        FoodRequest req = createPersistedFoodRequest("Ian", "555", RequestStatus.QUEUED, Severity.HIGH, false);
        Long id = req.getRequestId();

        mockMvc.perform(post("/api/requests/{id}/accept-severity", id)
                        .param("officerName", "Inspector Adams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.severity", is("HIGH")))
                .andExpect(jsonPath("$.officerReviewed", is(true)))
                .andExpect(jsonPath("$.reviewedBy", is("Inspector Adams")));
    }
}

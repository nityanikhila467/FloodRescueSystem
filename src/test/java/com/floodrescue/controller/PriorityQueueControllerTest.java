package com.floodrescue.controller;

import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.priority.PriorityManager;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.ZoneRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PriorityQueueControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PriorityManager priorityManager;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    private Zone testZone;

    @BeforeEach
    void setUp() {
        priorityManager.clear();
        testZone = zoneRepository.findAll().stream().findFirst().orElseGet(() -> {
            Zone z = new Zone("Queue Controller Zone", "HIGH", 2500, 1.5);
            return zoneRepository.save(z);
        });
    }

    @Test
    @DisplayName("GET /api/queue: returns requests in exact deterministic priority order (CRITICAL before MEDIUM)")
    void testGetQueuedRequestsReturnsDeterministicOrder() throws Exception {
        // Create MEDIUM severity food request
        FoodRequest food = new FoodRequest();
        food.setZone(testZone);
        food.setPeopleAffected(3);
        food.setDescription("Food request");
        food.setContactName("Secret Queue Citizen");
        food.setContactPhone("555-0011");
        food.setStatus(RequestStatus.QUEUED);
        food.setSeverity(Severity.MEDIUM);
        food.setImmediateDanger(false);
        food.setReviewRequired(false);
        food.setFoodPacketsRequired(5);
        food.setHoursSinceLastMeal(4);
        FoodRequest savedFood = emergencyRequestRepository.save(food);

        // Create CRITICAL severity medical request
        MedicalRequest med = new MedicalRequest();
        med.setZone(testZone);
        med.setPeopleAffected(2);
        med.setDescription("Urgent medical");
        med.setStatus(RequestStatus.QUEUED);
        med.setSeverity(Severity.CRITICAL);
        med.setImmediateDanger(true);
        med.setReviewRequired(false);
        med.setCriticalPatients(1);
        med.setMedicalKitsRequired(2);
        MedicalRequest savedMed = emergencyRequestRepository.save(med);

        // Enqueue both
        priorityManager.enqueue(savedFood);
        priorityManager.enqueue(savedMed);

        // Fetch queue snapshot
        MvcResult result = mockMvc.perform(get("/api/queue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", is(2)))
                .andExpect(jsonPath("$[0].severity", is("CRITICAL")))
                .andExpect(jsonPath("$[0].requestId", is(savedMed.getRequestId().intValue())))
                .andExpect(jsonPath("$[1].severity", is("MEDIUM")))
                .andExpect(jsonPath("$[1].requestId", is(savedFood.getRequestId().intValue())))
                .andReturn();

        // Privacy check
        String json = result.getResponse().getContentAsString();
        assertFalse(json.contains("Secret Queue Citizen"), "Contact name must not be present in queue API");
        assertFalse(json.contains("555-0011"), "Contact phone must not be present in queue API");
    }

    @Test
    @DisplayName("GET /api/queue: is strictly read-only and repeated invocations do not mutate queue state")
    void testQueueEndpointIsReadOnly() throws Exception {
        FoodRequest food = new FoodRequest();
        food.setZone(testZone);
        food.setPeopleAffected(1);
        food.setStatus(RequestStatus.QUEUED);
        food.setSeverity(Severity.LOW);
        food.setReviewRequired(false);
        food.setFoodPacketsRequired(2);
        FoodRequest saved = emergencyRequestRepository.save(food);
        priorityManager.enqueue(saved);

        int initialSize = priorityManager.getQueueSize();

        // Repeated reads
        mockMvc.perform(get("/api/queue")).andExpect(status().isOk());
        mockMvc.perform(get("/api/queue")).andExpect(status().isOk());
        mockMvc.perform(get("/api/queue")).andExpect(status().isOk());

        // Queue size must remain unchanged
        assertEquals(initialSize, priorityManager.getQueueSize());
    }

    @Test
    @DisplayName("Mutating queue endpoints (poll, sync) are not exposed and return 404 or 405")
    void testMutatingQueueEndpointsNotExposed() throws Exception {
        // POST /api/queue/poll should not be mapped
        mockMvc.perform(post("/api/queue/poll"))
                .andExpect(status().isNotFound());

        // POST /api/queue/sync should not be mapped
        mockMvc.perform(post("/api/queue/sync"))
                .andExpect(status().isNotFound());
    }
}

package com.floodrescue.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.floodrescue.dto.report.EmergencyReportDTO;
import com.floodrescue.dto.report.FoodNeedDTO;
import com.floodrescue.dto.report.MedicalNeedDTO;
import com.floodrescue.ml.SeverityPredictionResult;
import com.floodrescue.ml.SeverityPredictor;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestType;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.ZoneRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.LinkedHashSet;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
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
class EmergencyReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ZoneRepository zoneRepository;

    @MockBean
    private SeverityPredictor severityPredictor;

    private Zone testZone;

    @BeforeEach
    void setUp() {
        testZone = zoneRepository.findAll().stream().findFirst().orElseGet(() -> {
            Zone z = new Zone("Report Controller Zone", "HIGH", 4000, 2.1);
            return zoneRepository.save(z);
        });
    }

    @Test
    @DisplayName("POST /api/reports: valid multi-need report returns 201 Created with correlation ID and summary")
    void testSubmitValidReportReturns201Created() throws Exception {
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(testZone.getZoneId());
        report.setPeopleAffected(5);
        report.setDescription("Flooded basement with families needing shelter and rations");
        report.setImmediateDanger(true);
        report.setContactName("Test Citizen");
        report.setContactPhone("555-1234");

        Set<RequestType> types = new LinkedHashSet<>();
        types.add(RequestType.MEDICAL);
        types.add(RequestType.FOOD);
        report.setSelectedTypes(types);

        report.setMedicalDetails(new MedicalNeedDTO(1, 2, "Hypothermia"));
        report.setFoodDetails(new FoodNeedDTO(10, 6, "Vegetarian"));

        mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(report)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.correlationId", notNullValue()))
                .andExpect(jsonPath("$.zoneId", is(testZone.getZoneId())))
                .andExpect(jsonPath("$.zoneName", is(testZone.getZoneName())))
                .andExpect(jsonPath("$.totalRequestsCreated", is(2)))
                .andExpect(jsonPath("$.createdRequests", hasSize(2)))
                .andExpect(jsonPath("$.createdRequests[0].status", is("NEW")))
                .andExpect(jsonPath("$.createdRequests[0].severity").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/reports: validation error returns 400 Bad Request with structured fieldErrors")
    void testSubmitInvalidReportReturns400BadRequest() throws Exception {
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(testZone.getZoneId());
        report.setPeopleAffected(-5); // invalid: negative
        report.setSelectedTypes(new LinkedHashSet<>()); // invalid: empty types

        mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(report)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.fieldErrors.peopleAffected", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.selectedTypes", notNullValue()));
    }

    @Test
    @DisplayName("POST /api/reports: non-existent zoneId returns 404 Not Found")
    void testSubmitNonExistentZoneReturns404NotFound() throws Exception {
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(999999);
        report.setPeopleAffected(2);
        report.setDescription("Unknown zone report");

        Set<RequestType> types = new LinkedHashSet<>();
        types.add(RequestType.FOOD);
        report.setSelectedTypes(types);
        report.setFoodDetails(new FoodNeedDTO(5, 2, "None"));

        mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(report)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", containsString("Flood zone not found with ID: 999999")));
    }

    @Test
    @DisplayName("GET /api/reports/{correlationId}: existing session returns 200 OK and preserves caller privacy")
    void testGetRequestsByCorrelationIdReturns200AndPreservesPrivacy() throws Exception {
        // 1. Submit report
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(testZone.getZoneId());
        report.setPeopleAffected(3);
        report.setDescription("Water shortage");
        report.setContactName("Secret Citizen");
        report.setContactPhone("555-9876");

        Set<RequestType> types = new LinkedHashSet<>();
        types.add(RequestType.FOOD);
        report.setSelectedTypes(types);
        report.setFoodDetails(new FoodNeedDTO(8, 2, "None"));

        MvcResult submitResult = mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(report)))
                .andExpect(status().isCreated())
                .andReturn();

        String correlationId = objectMapper.readTree(submitResult.getResponse().getContentAsString())
                .get("correlationId").asText();

        // 2. Fetch by correlation ID
        MvcResult getResult = mockMvc.perform(get("/api/reports/{correlationId}", correlationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].correlationId", is(correlationId)))
                .andExpect(jsonPath("$[0].requestType", is("FOOD")))
                .andReturn();

        // Verify privacy: contactName and contactPhone MUST NOT be exposed in the response JSON
        String responseBody = getResult.getResponse().getContentAsString();
        assertFalse(responseBody.contains("Secret Citizen"), "Response must not leak citizen contactName");
        assertFalse(responseBody.contains("555-9876"), "Response must not leak citizen contactPhone");
    }

    @Test
    @DisplayName("GET /api/reports/{correlationId}: missing correlation ID returns 404 Not Found")
    void testGetNonExistentCorrelationIdReturns404() throws Exception {
        mockMvc.perform(get("/api/reports/{correlationId}", "NON-EXISTENT-CORRELATION-ID"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /api/reports/{correlationId}/assess: coordinates batch assessment and returns 200 OK")
    void testBatchAssessCorrelationIdReturns200() throws Exception {
        // 1. Submit report
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(testZone.getZoneId());
        report.setPeopleAffected(4);
        report.setDescription("Needs triage");

        Set<RequestType> types = new LinkedHashSet<>();
        types.add(RequestType.FOOD);
        report.setSelectedTypes(types);
        report.setFoodDetails(new FoodNeedDTO(15, 3, "None"));

        MvcResult submitResult = mockMvc.perform(post("/api/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(report)))
                .andExpect(status().isCreated())
                .andReturn();

        String correlationId = objectMapper.readTree(submitResult.getResponse().getContentAsString())
                .get("correlationId").asText();

        // 2. Mock prediction
        when(severityPredictor.predictSeverity(any()))
                .thenReturn(SeverityPredictionResult.success(Severity.CRITICAL, 0.95, "stub-0.1.0"));

        // 3. Trigger batch assessment
        mockMvc.perform(post("/api/reports/{correlationId}/assess", correlationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status", is("QUEUED")))
                .andExpect(jsonPath("$[0].severity", is("CRITICAL")))
                .andExpect(jsonPath("$[0].reviewRequired", is(false)));
    }

    @Test
    @DisplayName("POST /api/reports/{correlationId}/assess: non-existent correlation ID returns 404 Not Found")
    void testBatchAssessNonExistentCorrelationIdReturns404() throws Exception {
        mockMvc.perform(post("/api/reports/{correlationId}/assess", "NON-EXISTENT-ID"))
                .andExpect(status().isNotFound());
    }
}

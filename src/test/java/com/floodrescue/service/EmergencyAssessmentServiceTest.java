package com.floodrescue.service;

import com.floodrescue.dto.report.EmergencyReportDTO;
import com.floodrescue.dto.report.FoodNeedDTO;
import com.floodrescue.dto.report.ReportSubmissionResponseDTO;
import com.floodrescue.dto.report.WaterNeedDTO;
import com.floodrescue.ml.SeverityPredictionResult;
import com.floodrescue.ml.SeverityPredictor;
import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.WaterRequest;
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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
class EmergencyAssessmentServiceTest {

    @Autowired
    private EmergencyAssessmentService assessmentService;

    @Autowired
    private EmergencyReportingService reportingService;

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
        priorityManager.clear();
        testZone = zoneRepository.findAll().getFirst();
        assertNotNull(testZone);
    }

    private FoodRequest createPersistedNewRequest(int people, boolean immediateDanger) {
        FoodRequest req = new FoodRequest();
        req.setZone(testZone);
        req.setPeopleAffected(people);
        req.setDescription("Emergency assessment test request");
        req.setStatus(RequestStatus.NEW);
        req.setSeverity(null);
        req.setImmediateDanger(immediateDanger);
        req.setReviewRequired(false);
        req.setFoodPacketsRequired(10);
        req.setHoursSinceLastMeal(4);
        req.setCorrelationId("REP-TEST-123");
        return emergencyRequestRepository.save(req);
    }

    @Test
    @DisplayName("Successful prediction: updates severity, records ASSESSMENT event, and enqueues into priority queue")
    void testSuccessfulAssessment() {
        FoodRequest request = createPersistedNewRequest(5, false);
        Long id = request.getRequestId();

        when(severityPredictor.predictSeverity(any())).thenReturn(
                SeverityPredictionResult.success(Severity.HIGH, 0.92, "stub-0.1.0"));

        EmergencyRequest assessed = assessmentService.assessRequest(id);

        assertNotNull(assessed);
        assertEquals(Severity.HIGH, assessed.getSeverity());
        assertEquals(RequestStatus.QUEUED, assessed.getStatus());
        assertFalse(assessed.isReviewRequired());

        // Verify entity in repository
        EmergencyRequest dbRequest = emergencyRequestRepository.findById(id).orElseThrow();
        assertEquals(Severity.HIGH, dbRequest.getSeverity());
        assertEquals(RequestStatus.QUEUED, dbRequest.getStatus());
        assertFalse(dbRequest.isReviewRequired());

        // Verify history event in repository
        List<RequestEvent> events = historyRepository.findByRequestIdOrderByEventTimestampAsc(id);
        assertFalse(events.isEmpty());
        RequestEvent lastEvent = events.getLast();
        assertEquals("ASSESSMENT", lastEvent.getAction());
        assertEquals("ML_PREDICTOR", lastEvent.getActor());
        assertEquals(RequestStatus.ASSESSED.name(), lastEvent.getNewStatus());
        assertTrue(lastEvent.getDetails().contains("Severity predicted as HIGH"));

        // Verify presence in PriorityManager
        assertEquals(1, priorityManager.getQueueSize());
        assertTrue(priorityManager.peek().isPresent());
        assertEquals(id, priorityManager.peek().get().getRequestId());
    }

    @Test
    @DisplayName("Prediction failure: enforces zero fabrication, sets reviewRequired=true, logs ASSESSMENT_FAILED, not queued")
    void testFailedAssessmentZeroFabrication() {
        FoodRequest request = createPersistedNewRequest(3, false);
        Long id = request.getRequestId();

        when(severityPredictor.predictSeverity(any())).thenReturn(
                SeverityPredictionResult.failure("ML service unreachable: Connection refused"));

        EmergencyRequest assessed = assessmentService.assessRequest(id);

        assertNotNull(assessed);
        // Zero Fabrication Rule: severity MUST remain null
        assertNull(assessed.getSeverity(), "Severity must remain null on prediction failure; never fabricate a default");
        assertTrue(assessed.isReviewRequired(), "Request must be flagged reviewRequired=true on failure");
        assertEquals(RequestStatus.NEW, assessed.getStatus());

        // Verify entity in repository
        EmergencyRequest dbRequest = emergencyRequestRepository.findById(id).orElseThrow();
        assertNull(dbRequest.getSeverity());
        assertTrue(dbRequest.isReviewRequired());
        assertEquals(RequestStatus.NEW, dbRequest.getStatus());

        // Verify history audit record
        List<RequestEvent> events = historyRepository.findByRequestIdOrderByEventTimestampAsc(id);
        assertFalse(events.isEmpty());
        RequestEvent lastEvent = events.getLast();
        assertEquals("ASSESSMENT_FAILED", lastEvent.getAction());
        assertEquals("ML_PREDICTOR", lastEvent.getActor());
        assertTrue(lastEvent.getDetails().contains("Connection refused"));

        // Verify request is NOT in priority dispatch queue
        assertEquals(0, priorityManager.getQueueSize());

        // Verify request IS visible in review queue
        List<EmergencyRequest> reviewRequests = priorityManager.getPendingReviewRequests();
        assertTrue(reviewRequests.stream().anyMatch(r -> r.getRequestId().equals(id)));
    }

    @Test
    @DisplayName("Retry assessment: previously failed request can be reassessed successfully upon predictor recovery")
    void testRetryAssessmentAfterFailure() {
        FoodRequest request = createPersistedNewRequest(4, false);
        Long id = request.getRequestId();

        // 1. Initial attempt fails
        when(severityPredictor.predictSeverity(any())).thenReturn(
                SeverityPredictionResult.failure("Timeout waiting for ML service"));

        assessmentService.assessRequest(id);
        EmergencyRequest dbAfterFailure = emergencyRequestRepository.findById(id).orElseThrow();
        assertNull(dbAfterFailure.getSeverity());
        assertTrue(dbAfterFailure.isReviewRequired());
        assertEquals(0, priorityManager.getQueueSize());

        // 2. Predictor recovers on retry
        when(severityPredictor.predictSeverity(any())).thenReturn(
                SeverityPredictionResult.success(Severity.MEDIUM, 0.88, "stub-0.1.0"));

        EmergencyRequest dbAfterRetry = assessmentService.assessRequest(id);

        assertEquals(Severity.MEDIUM, dbAfterRetry.getSeverity());
        assertEquals(RequestStatus.QUEUED, dbAfterRetry.getStatus());
        assertFalse(dbAfterRetry.isReviewRequired());
        assertEquals(1, priorityManager.getQueueSize());
        assertEquals(id, priorityManager.peek().orElseThrow().getRequestId());
    }

    @Test
    @DisplayName("Batch assessment: all requests under a correlation ID are assessed and enqueued in deterministic priority order")
    void testBatchAssessmentByCorrelationId() {
        // Submit multi-need report with FOOD and WATER
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(testZone.getZoneId());
        report.setPeopleAffected(6);
        report.setDescription("Multi-need intake for batch assessment test");

        Set<RequestType> types = new LinkedHashSet<>();
        types.add(RequestType.FOOD);
        types.add(RequestType.WATER);
        report.setSelectedTypes(types);
        report.setFoodDetails(new FoodNeedDTO(12, 3, "None"));
        report.setWaterDetails(new WaterNeedDTO(30.0));

        ReportSubmissionResponseDTO response = reportingService.submitReport(report);
        String correlationId = response.getCorrelationId();

        // Configure mock predictions: FOOD -> MEDIUM, WATER -> CRITICAL
        when(severityPredictor.predictSeverity(any())).thenAnswer(invocation -> {
            EmergencyRequest req = invocation.getArgument(0);
            if (req instanceof FoodRequest) {
                return SeverityPredictionResult.success(Severity.MEDIUM, 0.85, "stub-0.1.0");
            } else {
                return SeverityPredictionResult.success(Severity.CRITICAL, 0.95, "stub-0.1.0");
            }
        });

        List<EmergencyRequest> assessed = assessmentService.assessRequestsByCorrelationId(correlationId);
        assertEquals(2, assessed.size());

        // Verify in-memory priority queue contains both and is ordered CRITICAL before MEDIUM
        assertEquals(2, priorityManager.getQueueSize());
        EmergencyRequest head = priorityManager.poll().orElseThrow();
        assertEquals(Severity.CRITICAL, head.getSeverity());
        EmergencyRequest second = priorityManager.poll().orElseThrow();
        assertEquals(Severity.MEDIUM, second.getSeverity());
    }

    @Test
    @DisplayName("Safeguard: already assessed and queued request is not reassessed to prevent duplicate events")
    void testAlreadyQueuedRequestNotReassessed() {
        FoodRequest request = createPersistedNewRequest(5, false);
        Long id = request.getRequestId();

        when(severityPredictor.predictSeverity(any())).thenReturn(
                SeverityPredictionResult.success(Severity.HIGH, 0.90, "stub-0.1.0"));

        // First assessment
        assessmentService.assessRequest(id);
        int historyCount = historyRepository.findByRequestIdOrderByEventTimestampAsc(id).size();

        // Second assessment attempt on already queued request
        EmergencyRequest secondCallResult = assessmentService.assessRequest(id);
        assertEquals(RequestStatus.QUEUED, secondCallResult.getStatus());

        // Verify history count did not increment and priority queue size remains 1 (no duplicates)
        assertEquals(historyCount, historyRepository.findByRequestIdOrderByEventTimestampAsc(id).size());
        assertEquals(1, priorityManager.getQueueSize());
    }

    @Test
    @DisplayName("Invalid requests: non-existent ID throws IllegalArgumentException")
    void testAssessNonExistentRequestThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> assessmentService.assessRequest(99999L));
    }

    @Test
    @DisplayName("Lifecycle guard: attempting to assess an ASSIGNED or RESOLVED request throws IllegalStateException")
    void testAssessActiveOrTerminalRequestThrowsException() {
        FoodRequest request = createPersistedNewRequest(2, false);
        request.setStatus(RequestStatus.ASSIGNED);
        emergencyRequestRepository.save(request);

        assertThrows(IllegalStateException.class, () -> assessmentService.assessRequest(request.getRequestId()));
    }

    @Test
    @DisplayName("Batch assessment: handled ML failure for one request does not prevent another request's successful assessment from being persisted and queued")
    void testAssessRequestsByCorrelationIdPartialFailurePreservesSuccessfulAssessment() {
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(testZone.getZoneId());
        report.setPeopleAffected(8);
        report.setDescription("Multi-need intake for partial failure test");

        Set<RequestType> types = new LinkedHashSet<>();
        types.add(RequestType.FOOD);
        types.add(RequestType.WATER);
        report.setSelectedTypes(types);
        report.setFoodDetails(new FoodNeedDTO(20, 4, "None"));
        report.setWaterDetails(new WaterNeedDTO(50.0));

        ReportSubmissionResponseDTO response = reportingService.submitReport(report);
        String correlationId = response.getCorrelationId();

        // Configure mock predictions: FOOD succeeds (HIGH), WATER fails (service unavailable)
        when(severityPredictor.predictSeverity(any())).thenAnswer(invocation -> {
            EmergencyRequest req = invocation.getArgument(0);
            if (req instanceof FoodRequest) {
                return SeverityPredictionResult.success(Severity.HIGH, 0.92, "stub-0.1.0");
            } else {
                return SeverityPredictionResult.failure("HTTP 503 Service Unavailable");
            }
        });

        List<EmergencyRequest> assessed = assessmentService.assessRequestsByCorrelationId(correlationId);
        assertEquals(2, assessed.size());

        // Find the individual assessed requests from the repository
        List<EmergencyRequest> persisted = emergencyRequestRepository.findByCorrelationId(correlationId);
        assertEquals(2, persisted.size());

        EmergencyRequest foodPersisted = persisted.stream()
                .filter(r -> r instanceof FoodRequest)
                .findFirst()
                .orElseThrow();
        assertEquals(RequestStatus.QUEUED, foodPersisted.getStatus());
        assertEquals(Severity.HIGH, foodPersisted.getSeverity());
        assertFalse(foodPersisted.isReviewRequired());

        EmergencyRequest waterPersisted = persisted.stream()
                .filter(r -> r instanceof WaterRequest)
                .findFirst()
                .orElseThrow();
        assertEquals(RequestStatus.NEW, waterPersisted.getStatus());
        assertNull(waterPersisted.getSeverity());
        assertTrue(waterPersisted.isReviewRequired());

        // In-memory queue must contain strictly the eligible FoodRequest
        assertEquals(1, priorityManager.getQueueSize());
        EmergencyRequest queuedItem = priorityManager.peek().orElseThrow();
        assertEquals(foodPersisted.getRequestId(), queuedItem.getRequestId());

        // Review list must include the WaterRequest
        List<EmergencyRequest> reviewList = priorityManager.getPendingReviewRequests();
        assertTrue(reviewList.stream().anyMatch(r -> r.getRequestId().equals(waterPersisted.getRequestId())));
    }

    @Test
    @DisplayName("Officer override: successfully changes severity, records audit event, and reorders priority queue")
    void testOfficerOverrideSeveritySuccess() {
        // Create request with initial MEDIUM severity in queue
        FoodRequest request = createPersistedNewRequest(2, false);
        Long id = request.getRequestId();

        when(severityPredictor.predictSeverity(any())).thenReturn(
                SeverityPredictionResult.success(Severity.MEDIUM, 0.85, "stub-0.1.0"));

        assessmentService.assessRequest(id);
        EmergencyRequest initial = emergencyRequestRepository.findById(id).orElseThrow();
        assertEquals(Severity.MEDIUM, initial.getSeverity());

        // Officer overrides to CRITICAL with reason
        String reason = "Water basin elevation surged 1.5m unexpectedly";
        String officer = "Captain Miller";

        EmergencyRequest overridden = assessmentService.overrideSeverity(id, Severity.CRITICAL, reason, officer);

        assertNotNull(overridden);
        assertEquals(Severity.CRITICAL, overridden.getSeverity());
        assertEquals(reason, overridden.getOverrideReason());
        assertEquals(officer, overridden.getReviewedBy());
        assertNotNull(overridden.getReviewedAt());
        assertTrue(overridden.isOfficerReviewed());
        assertFalse(overridden.isReviewRequired());
        assertEquals(RequestStatus.QUEUED, overridden.getStatus());

        // Verify entity persisted in repository
        EmergencyRequest dbRequest = emergencyRequestRepository.findById(id).orElseThrow();
        assertEquals(Severity.CRITICAL, dbRequest.getSeverity());
        assertEquals(reason, dbRequest.getOverrideReason());
        assertEquals(officer, dbRequest.getReviewedBy());

        // Verify audit event in request history
        List<RequestEvent> history = historyRepository.findByRequestIdOrderByEventTimestampAsc(id);
        assertFalse(history.isEmpty());
        RequestEvent lastEvent = history.getLast();
        assertEquals("OFFICER_OVERRIDE", lastEvent.getAction());
        assertEquals(officer, lastEvent.getActor());
        assertTrue(lastEvent.getDetails().contains("CRITICAL"));
        assertTrue(lastEvent.getDetails().contains(reason));

        // Verify priority queue has the overridden request at head
        assertEquals(id, priorityManager.peek().orElseThrow().getRequestId());
    }

    @Test
    @DisplayName("Officer override: rejects override when reason is blank or null")
    void testOfficerOverrideRequiresReason() {
        FoodRequest request = createPersistedNewRequest(2, false);
        Long id = request.getRequestId();

        assertThrows(IllegalArgumentException.class, () ->
                assessmentService.overrideSeverity(id, Severity.HIGH, null, "Officer"));

        assertThrows(IllegalArgumentException.class, () ->
                assessmentService.overrideSeverity(id, Severity.HIGH, "   ", "Officer"));
    }

    @Test
    @DisplayName("Officer accepts ML severity: retains severity, marks reviewed, and logs SEVERITY_ACCEPTED event")
    void testOfficerAcceptSeveritySuccess() {
        FoodRequest request = createPersistedNewRequest(6, false);
        Long id = request.getRequestId();

        when(severityPredictor.predictSeverity(any())).thenReturn(
                SeverityPredictionResult.success(Severity.HIGH, 0.90, "stub-0.1.0"));

        assessmentService.assessRequest(id);

        EmergencyRequest accepted = assessmentService.acceptSeverity(id, "Inspector Adams");

        assertNotNull(accepted);
        assertEquals(Severity.HIGH, accepted.getSeverity());
        assertTrue(accepted.isOfficerReviewed());
        assertEquals("Inspector Adams", accepted.getReviewedBy());
        assertNotNull(accepted.getReviewedAt());

        List<RequestEvent> history = historyRepository.findByRequestIdOrderByEventTimestampAsc(id);
        RequestEvent lastEvent = history.getLast();
        assertEquals("SEVERITY_ACCEPTED", lastEvent.getAction());
        assertEquals("Inspector Adams", lastEvent.getActor());
        assertTrue(lastEvent.getDetails().contains("HIGH"));
    }
}

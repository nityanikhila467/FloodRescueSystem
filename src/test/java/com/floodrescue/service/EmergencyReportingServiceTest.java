package com.floodrescue.service;

import com.floodrescue.dto.report.EmergencyReportDTO;
import com.floodrescue.dto.report.EvacuationNeedDTO;
import com.floodrescue.dto.report.FoodNeedDTO;
import com.floodrescue.dto.report.MedicalNeedDTO;
import com.floodrescue.dto.report.ReportSubmissionResponseDTO;
import com.floodrescue.dto.report.RescueNeedDTO;
import com.floodrescue.dto.report.WaterNeedDTO;
import com.floodrescue.exception.ValidationException;
import com.floodrescue.exception.ZoneNotFoundException;
import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.RescueRequest;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.AccessDifficulty;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.RequestType;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.repository.ZoneRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;

@SpringBootTest
class EmergencyReportingServiceTest {

    @Autowired
    private EmergencyReportingService reportingService;

    @Autowired
    private ZoneRepository zoneRepository;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @SpyBean
    private HistoryRepository historyRepository;

    @Autowired
    private jakarta.persistence.EntityManager entityManager;

    private Zone testZone;

    @BeforeEach
    void setUp() {
        List<Zone> zones = zoneRepository.findAll();
        assertFalse(zones.isEmpty(), "Seed zones must exist");
        testZone = zones.getFirst();
    }

    @Test
    @DisplayName("Valid single-need report creates 1 typed request with status NEW, null severity, and history event")
    void testValidSingleNeedReport() {
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(testZone.getZoneId());
        report.setPeopleAffected(5);
        report.setDescription("Flood water entered ground floor pantry");
        report.setContactName("John Doe");
        report.setContactPhone("555-0199");
        report.setSelectedTypes(Set.of(RequestType.FOOD));

        FoodNeedDTO foodDTO = new FoodNeedDTO(15, 8, "No pork");
        report.setFoodDetails(foodDTO);

        ReportSubmissionResponseDTO response = reportingService.submitReport(report);

        assertNotNull(response);
        assertNotNull(response.getCorrelationId());
        assertEquals(1, response.getTotalRequestsCreated());
        assertEquals(1, response.getCreatedRequests().size());

        var created = response.getCreatedRequests().getFirst();
        assertEquals(RequestType.FOOD, created.getRequestType());
        assertEquals("FOOD", created.getRequestTypeLabel());
        assertEquals(RequestStatus.NEW, created.getStatus());
        assertNull(created.getSeverity(), "Severity must remain unassigned until assessment");
        assertEquals(5, created.getPeopleAffected());
        assertNotNull(created.getReportedAt());

        // Verify entity in DB
        EmergencyRequest dbRequest = emergencyRequestRepository.findById(created.getRequestId()).orElseThrow();
        assertTrue(dbRequest instanceof FoodRequest);
        FoodRequest foodReq = (FoodRequest) dbRequest;
        assertEquals(15, foodReq.getFoodPacketsRequired());
        assertEquals(8, foodReq.getHoursSinceLastMeal());
        assertEquals("No pork", foodReq.getDietaryRestrictions());
        assertEquals(response.getCorrelationId(), foodReq.getCorrelationId());

        // Verify history event in DB
        List<RequestEvent> events = historyRepository.findByRequestIdOrderByEventTimestampAsc(created.getRequestId());
        assertEquals(1, events.size());
        RequestEvent event = events.getFirst();
        assertEquals("SUBMISSION", event.getAction());
        assertEquals(RequestStatus.NEW.name(), event.getNewStatus());
        assertEquals("CITIZEN_REPORTER", event.getActor());
        assertEquals(response.getCorrelationId(), event.getCorrelationId());
    }

    @Test
    @DisplayName("Valid multi-need report creates distinct typed requests linked by one correlation ID")
    void testValidMultiNeedReport() {
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(testZone.getZoneId());
        report.setPeopleAffected(8);
        report.setDescription("Multiple families isolated in flooded residential complex");
        report.setImmediateDanger(true);

        Set<RequestType> types = new HashSet<>();
        types.add(RequestType.MEDICAL);
        types.add(RequestType.WATER);
        types.add(RequestType.RESCUE);
        report.setSelectedTypes(types);

        report.setMedicalDetails(new MedicalNeedDTO(2, 3, "Asthma inhaler needed"));
        report.setWaterDetails(new WaterNeedDTO(50.0));
        report.setRescueDetails(new RescueNeedDTO(4, AccessDifficulty.DIFFICULT, "Fast water current"));

        ReportSubmissionResponseDTO response = reportingService.submitReport(report);

        assertNotNull(response);
        assertNotNull(response.getCorrelationId());
        assertEquals(3, response.getTotalRequestsCreated());

        // Verify 3 distinct requests share the same correlationId
        List<EmergencyRequest> linkedRequests = emergencyRequestRepository.findByCorrelationId(response.getCorrelationId());
        assertEquals(3, linkedRequests.size(), "All 3 requests must be retrievable by correlation ID");

        // Verify distinct request IDs
        Set<Long> requestIds = new HashSet<>();
        boolean hasMedical = false, hasWater = false, hasRescue = false;

        for (EmergencyRequest req : linkedRequests) {
            requestIds.add(req.getRequestId());
            assertEquals(RequestStatus.NEW, req.getStatus());
            assertNull(req.getSeverity(), "Severity must not be fabricated");
            assertTrue(req.isImmediateDanger());
            assertEquals(testZone.getZoneId(), req.getZone().getZoneId());

            if (req instanceof MedicalRequest med) {
                hasMedical = true;
                assertEquals(2, med.getCriticalPatients());
            } else if (req instanceof WaterRequest w) {
                hasWater = true;
                assertEquals(50.0, w.getWaterLitresRequired());
            } else if (req instanceof RescueRequest res) {
                hasRescue = true;
                assertEquals(4, res.getPeopleInImmediateDanger());
                assertEquals(AccessDifficulty.DIFFICULT, res.getAccessDifficulty());
            }
        }

        assertEquals(3, requestIds.size(), "Each request must receive a unique generated ID");
        assertTrue(hasMedical && hasWater && hasRescue, "All three selected types must be instantiated");

        // Verify history events for correlation ID
        List<RequestEvent> history = historyRepository.findByCorrelationIdOrderByEventTimestampAsc(response.getCorrelationId());
        assertEquals(3, history.size(), "Each request must have an audit history record");
    }

    @Test
    @DisplayName("Validation fails when no request types are selected")
    void testValidationFailsWhenNoTypesSelected() {
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(testZone.getZoneId());
        report.setPeopleAffected(2);
        report.setSelectedTypes(Set.of());

        ValidationException ex = assertThrows(ValidationException.class, () -> reportingService.submitReport(report));
        assertTrue(ex.getFieldErrors().containsKey("selectedTypes"));
    }

    @Test
    @DisplayName("Validation fails when required subtype details are missing")
    void testValidationFailsWhenSubtypeDetailsMissing() {
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(testZone.getZoneId());
        report.setPeopleAffected(3);
        report.setSelectedTypes(Set.of(RequestType.MEDICAL));
        report.setMedicalDetails(null); // Missing required details

        ValidationException ex = assertThrows(ValidationException.class, () -> reportingService.submitReport(report));
        assertTrue(ex.getFieldErrors().containsKey("medicalDetails"));
    }

    @Test
    @DisplayName("Validation fails on invalid numeric bounds and negative values")
    void testValidationFailsOnNumericBounds() {
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(testZone.getZoneId());

        Set<RequestType> types = Set.of(RequestType.MEDICAL, RequestType.WATER, RequestType.EVACUATION);
        report.setSelectedTypes(types);

        // Medical: negative criticalPatients, negative patients, negative kits
        report.setMedicalDetails(new MedicalNeedDTO(-1, -2, -1, "Condition"));
        // Water: waterLitresRequired <= 0
        report.setWaterDetails(new WaterNeedDTO(0.0));
        // Evacuation: negative children, negative elderly
        report.setEvacuationDetails(new EvacuationNeedDTO(-1, -2, "Shelter"));

        ValidationException ex = assertThrows(ValidationException.class, () -> reportingService.submitReport(report));
        assertTrue(ex.getFieldErrors().containsKey("medicalDetails.criticalPatients"));
        assertTrue(ex.getFieldErrors().containsKey("medicalDetails.patients"));
        assertTrue(ex.getFieldErrors().containsKey("medicalDetails.medicalKitsRequired"));
        assertTrue(ex.getFieldErrors().containsKey("waterDetails.waterLitresRequired"));
        assertTrue(ex.getFieldErrors().containsKey("evacuationDetails.children"));
        assertTrue(ex.getFieldErrors().containsKey("evacuationDetails.elderly"));
    }

    @AfterEach
    void tearDown() {
        reset(historyRepository);
    }

    @Test
    @DisplayName("Report submission with unknown zone throws ZoneNotFoundException without persisting")
    void testUnknownZoneThrowsException() {
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(99999); // Non-existent zone
        report.setPeopleAffected(2);
        report.setSelectedTypes(Set.of(RequestType.FOOD));
        report.setFoodDetails(new FoodNeedDTO(10, 2, "None"));

        assertThrows(ZoneNotFoundException.class, () -> reportingService.submitReport(report));
    }

    @Test
    @DisplayName("Contact phone validation: 20 chars accepted, 21 chars rejected, optional null accepted")
    void testContactPhoneBoundaryCases() {
        // Case 1: Phone length exactly 20 characters is accepted
        EmergencyReportDTO validReport = new EmergencyReportDTO();
        validReport.setZoneId(testZone.getZoneId());
        validReport.setPeopleAffected(2);
        validReport.setSelectedTypes(Set.of(RequestType.FOOD));
        validReport.setFoodDetails(new FoodNeedDTO(5, 1, null));
        validReport.setContactPhone("12345678901234567890"); // Exactly 20 chars
        ReportSubmissionResponseDTO response = reportingService.submitReport(validReport);
        assertNotNull(response);

        // Case 2: Phone length 21 characters is rejected with ValidationException
        EmergencyReportDTO invalidReport = new EmergencyReportDTO();
        invalidReport.setZoneId(testZone.getZoneId());
        invalidReport.setPeopleAffected(2);
        invalidReport.setSelectedTypes(Set.of(RequestType.FOOD));
        invalidReport.setFoodDetails(new FoodNeedDTO(5, 1, null));
        invalidReport.setContactPhone("123456789012345678901"); // 21 chars (> 20)
        ValidationException ex = assertThrows(ValidationException.class, () -> reportingService.submitReport(invalidReport));
        assertTrue(ex.getFieldErrors().containsKey("contactPhone"));
        assertEquals("Contact phone cannot exceed 20 characters", ex.getFieldErrors().get("contactPhone"));

        // Case 3: Phone is optional (null) is accepted
        EmergencyReportDTO nullPhoneReport = new EmergencyReportDTO();
        nullPhoneReport.setZoneId(testZone.getZoneId());
        nullPhoneReport.setPeopleAffected(2);
        nullPhoneReport.setSelectedTypes(Set.of(RequestType.FOOD));
        nullPhoneReport.setFoodDetails(new FoodNeedDTO(5, 1, null));
        nullPhoneReport.setContactPhone(null);
        ReportSubmissionResponseDTO nullResponse = reportingService.submitReport(nullPhoneReport);
        assertNotNull(nullResponse);
    }

    @Test
    @DisplayName("Selected types containing null element is rejected gracefully without NullPointerException")
    void testNullElementInSelectedTypesRejectedGracefully() {
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(testZone.getZoneId());
        report.setPeopleAffected(2);

        Set<RequestType> typesWithNull = new HashSet<>();
        typesWithNull.add(null);
        typesWithNull.add(RequestType.FOOD);
        report.setSelectedTypes(typesWithNull);
        report.setFoodDetails(new FoodNeedDTO(5, 1, null));

        ValidationException ex = assertThrows(ValidationException.class, () -> reportingService.submitReport(report));
        assertTrue(ex.getFieldErrors().containsKey("selectedTypes"));
        assertEquals("Selected request types must not contain null elements", ex.getFieldErrors().get("selectedTypes"));
    }

    @Test
    @DisplayName("Irrelevant subtype details supplied for unselected types are consistently rejected")
    void testIrrelevantSubtypeDetailsRejected() {
        // Only FOOD is selected, but medical details are also provided
        EmergencyReportDTO report1 = new EmergencyReportDTO();
        report1.setZoneId(testZone.getZoneId());
        report1.setPeopleAffected(3);
        report1.setSelectedTypes(Set.of(RequestType.FOOD));
        report1.setFoodDetails(new FoodNeedDTO(6, 2, null));
        report1.setMedicalDetails(new MedicalNeedDTO(1, 1, "Cold"));

        ValidationException ex1 = assertThrows(ValidationException.class, () -> reportingService.submitReport(report1));
        assertTrue(ex1.getFieldErrors().containsKey("medicalDetails"));
        assertEquals("Medical details must not be provided when MEDICAL type is not selected",
                ex1.getFieldErrors().get("medicalDetails"));

        // Only MEDICAL is selected, but food details are also provided
        EmergencyReportDTO report2 = new EmergencyReportDTO();
        report2.setZoneId(testZone.getZoneId());
        report2.setPeopleAffected(3);
        report2.setSelectedTypes(Set.of(RequestType.MEDICAL));
        report2.setMedicalDetails(new MedicalNeedDTO(1, 1, "Fever"));
        report2.setFoodDetails(new FoodNeedDTO(6, 2, null));

        ValidationException ex2 = assertThrows(ValidationException.class, () -> reportingService.submitReport(report2));
        assertTrue(ex2.getFieldErrors().containsKey("foodDetails"));

        // Only RESCUE is selected, but water details are also provided
        EmergencyReportDTO report3 = new EmergencyReportDTO();
        report3.setZoneId(testZone.getZoneId());
        report3.setPeopleAffected(3);
        report3.setSelectedTypes(Set.of(RequestType.RESCUE));
        report3.setRescueDetails(new RescueNeedDTO(2, AccessDifficulty.EASY, null));
        report3.setWaterDetails(new WaterNeedDTO(20.0));

        ValidationException ex3 = assertThrows(ValidationException.class, () -> reportingService.submitReport(report3));
        assertTrue(ex3.getFieldErrors().containsKey("waterDetails"));

        // Only WATER is selected, but rescue details are also provided
        EmergencyReportDTO report4 = new EmergencyReportDTO();
        report4.setZoneId(testZone.getZoneId());
        report4.setPeopleAffected(3);
        report4.setSelectedTypes(Set.of(RequestType.WATER));
        report4.setWaterDetails(new WaterNeedDTO(20.0));
        report4.setRescueDetails(new RescueNeedDTO(2, AccessDifficulty.EASY, null));

        ValidationException ex4 = assertThrows(ValidationException.class, () -> reportingService.submitReport(report4));
        assertTrue(ex4.getFieldErrors().containsKey("rescueDetails"));

        // Only FOOD is selected, but evacuation details are also provided
        EmergencyReportDTO report5 = new EmergencyReportDTO();
        report5.setZoneId(testZone.getZoneId());
        report5.setPeopleAffected(3);
        report5.setSelectedTypes(Set.of(RequestType.FOOD));
        report5.setFoodDetails(new FoodNeedDTO(6, 2, null));
        report5.setEvacuationDetails(new EvacuationNeedDTO(1, 0, "Camp A"));

        ValidationException ex5 = assertThrows(ValidationException.class, () -> reportingService.submitReport(report5));
        assertTrue(ex5.getFieldErrors().containsKey("evacuationDetails"));

        // Valid case: unselected subtypes are null -> accepted without error
        EmergencyReportDTO validReport = new EmergencyReportDTO();
        validReport.setZoneId(testZone.getZoneId());
        validReport.setPeopleAffected(3);
        validReport.setSelectedTypes(Set.of(RequestType.FOOD));
        validReport.setFoodDetails(new FoodNeedDTO(6, 2, null));
        assertNull(validReport.getMedicalDetails());
        assertNull(validReport.getWaterDetails());
        assertNull(validReport.getRescueDetails());
        assertNull(validReport.getEvacuationDetails());

        ReportSubmissionResponseDTO validResponse = reportingService.submitReport(validReport);
        assertNotNull(validResponse);
        assertEquals(1, validResponse.getTotalRequestsCreated());
    }

    @Test
    @DisplayName("Transactional rollback: persistence failure partway through multi-need submission leaves 0 requests and 0 history events")
    void testTransactionalRollbackOnPartialFailure() {
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(testZone.getZoneId());
        report.setPeopleAffected(6);
        report.setDescription("Multi-need submission that must atomically rollback on persistence failure");

        // Deterministic iteration order: FOOD first, then WATER
        Set<RequestType> types = new LinkedHashSet<>();
        types.add(RequestType.FOOD);
        types.add(RequestType.WATER);
        report.setSelectedTypes(types);
        report.setFoodDetails(new FoodNeedDTO(10, 4, "None"));
        report.setWaterDetails(new WaterNeedDTO(25.0));

        long requestCountBefore = emergencyRequestRepository.count();
        long historyCountBefore = historyRepository.count();

        // Simulate database persistence failure on the 2nd history event save (WATER request event)
        // 1st request (FOOD) and 1st event (FOOD) succeed; 2nd request (WATER) succeeds; 2nd event throws.
        AtomicInteger eventSaveCount = new AtomicInteger(0);
        doAnswer(invocation -> {
            if (eventSaveCount.incrementAndGet() == 2) {
                throw new RuntimeException("Simulated database failure partway through multi-need transaction");
            }
            RequestEvent event = invocation.getArgument(0);
            entityManager.persist(event);
            return event;
        }).when(historyRepository).save(any(RequestEvent.class));

        // Attempt submission - should throw the simulated exception
        RuntimeException thrown = assertThrows(RuntimeException.class, () -> reportingService.submitReport(report));
        assertEquals("Simulated database failure partway through multi-need transaction", thrown.getMessage());

        // Verify genuine transactional rollback across the boundary:
        // Neither the 1st request (FOOD) nor any history events from this failed submission remain persisted
        long requestCountAfter = emergencyRequestRepository.count();
        long historyCountAfter = historyRepository.count();

        assertEquals(requestCountBefore, requestCountAfter,
                "All requests created prior to the failure must be rolled back");
        assertEquals(historyCountBefore, historyCountAfter,
                "All history events created prior to the failure must be rolled back");
    }
}

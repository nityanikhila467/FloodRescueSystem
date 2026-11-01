package com.floodrescue;

import com.floodrescue.controller.ZoneController;
import com.floodrescue.dto.report.EmergencyReportDTO;
import com.floodrescue.dto.report.EvacuationNeedDTO;
import com.floodrescue.dto.report.FoodNeedDTO;
import com.floodrescue.dto.report.MedicalNeedDTO;
import com.floodrescue.dto.report.ReportSubmissionResponseDTO;
import com.floodrescue.dto.report.RescueNeedDTO;
import com.floodrescue.dto.report.WaterNeedDTO;
import com.floodrescue.exception.ValidationException;
import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.EvacuationRequest;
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
import com.floodrescue.service.EmergencyReportingService;
import com.floodrescue.validation.RequestValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class FloodRescueSystemApplicationTests {

    @Autowired
    private ZoneRepository zoneRepository;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private HistoryRepository historyRepository;

    @Autowired
    private ZoneController zoneController;

    @Autowired
    private RequestValidator requestValidator;

    @Autowired
    private EmergencyReportingService reportingService;

    @Test
    @DisplayName("Application context successfully injects required repositories")
    void contextLoads() {
        assertNotNull(zoneRepository, "ZoneRepository bean should be injected");
        assertNotNull(emergencyRequestRepository, "EmergencyRequestRepository bean should be injected");
        assertNotNull(historyRepository, "HistoryRepository bean should be injected");
        assertNotNull(zoneController, "ZoneController bean should be injected");
        assertNotNull(requestValidator, "RequestValidator bean should be injected");
        assertNotNull(reportingService, "EmergencyReportingService bean should be injected");
    }

    @Test
    @DisplayName("1. Zone initialization creates the four intended zones (Zone A-D) exactly once")
    void testZoneInitializationCreatesFourIntendedZonesExactlyOnce() {
        List<Zone> zones = zoneRepository.findAll();
        assertNotNull(zones, "Zones list should not be null");
        assertEquals(4, zones.size(), "There must be exactly 4 predefined zones initialized");

        Set<String> zoneNames = zones.stream().map(Zone::getZoneName).collect(Collectors.toSet());
        assertEquals(Set.of("Zone A", "Zone B", "Zone C", "Zone D"), zoneNames,
                "Zones must be named Zone A, Zone B, Zone C, and Zone D");

        for (Zone z : zones) {
            assertTrue(z.getPopulation() >= 0, "Population must be non-negative");
            assertTrue(z.getWaterLevel() >= 0.0, "Water level must be non-negative");
        }
    }

    @Test
    @DisplayName("2. Zone names appear correctly in relevant API responses")
    void testZoneNamesAppearCorrectlyInZoneApiResponses() {
        ResponseEntity<List<Zone>> response = zoneController.getAllZones();
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());

        List<Zone> body = response.getBody();
        assertNotNull(body);
        assertEquals(4, body.size());

        Set<String> names = body.stream().map(Zone::getZoneName).collect(Collectors.toSet());
        assertTrue(names.contains("Zone A"));
        assertTrue(names.contains("Zone B"));
        assertTrue(names.contains("Zone C"));
        assertTrue(names.contains("Zone D"));
    }

    @Test
    @DisplayName("3. Medical Aid stores critical patients, non-critical patients, and medical kits independently")
    void testMedicalAidStoresCountsIndependently() {
        Zone zone = zoneRepository.findAll().getFirst();

        MedicalRequest med = new MedicalRequest();
        med.setZone(zone);
        med.setCriticalPatients(2);
        med.setPatients(5);
        med.setMedicalKitsRequired(3);
        med.setMedicalCondition("Fractures and lacerations");

        MedicalRequest saved = emergencyRequestRepository.save(med);
        assertNotNull(saved.getRequestId());

        MedicalRequest reloaded = (MedicalRequest) emergencyRequestRepository.findById(saved.getRequestId()).orElseThrow();
        assertEquals(2, reloaded.getCriticalPatients(), "Critical patients must be stored independently");
        assertEquals(5, reloaded.getPatients(), "Patients count must be stored independently");
        assertEquals(3, reloaded.getMedicalKitsRequired(), "Medical kits must be stored independently");
        assertEquals(7, reloaded.getPeopleAffected(), "People affected should equal criticalPatients + patients");
        assertTrue(reloaded.getSpecificDetails().contains("Critical Patients: 2"));
        assertTrue(reloaded.getSpecificDetails().contains("Patients: 5"));
        assertTrue(reloaded.getSpecificDetails().contains("Kits Needed: 3"));
    }

    @Test
    @DisplayName("4. The Patients field does not include the critical-patient count")
    void testPatientsFieldDoesNotIncludeCriticalPatientCount() {
        MedicalRequest med = new MedicalRequest(2, 5, 3, "Asthma");
        assertEquals(2, med.getCriticalPatients());
        assertEquals(5, med.getPatients(), "Patients field must explicitly exclude critical patients");
        assertNotEquals(med.getPatients(), med.getCriticalPatients() + med.getPatients(),
                "Patients field must not be conflated with total patients");
    }

    @Test
    @DisplayName("5. Tactical Rescue stores one People in Immediate Danger count without duplicate old counts")
    void testTacticalRescueStoresOneDangerCount() {
        Zone zone = zoneRepository.findAll().getFirst();

        RescueRequest rescue = new RescueRequest();
        rescue.setZone(zone);
        rescue.setPeopleInImmediateDanger(4);
        rescue.setAccessDifficulty(AccessDifficulty.DIFFICULT);
        rescue.setHazardDetails("Submerged vehicle, live wire");

        RescueRequest saved = emergencyRequestRepository.save(rescue);
        RescueRequest reloaded = (RescueRequest) emergencyRequestRepository.findById(saved.getRequestId()).orElseThrow();

        assertEquals(4, reloaded.getPeopleInImmediateDanger());
        assertEquals(AccessDifficulty.DIFFICULT, reloaded.getAccessDifficulty());
        assertEquals("Submerged vehicle, live wire", reloaded.getHazardDetails());
        assertTrue(reloaded.isImmediateDanger(), "Setting people in danger > 0 must flag immediate danger");
        assertTrue(reloaded.getSpecificDetails().contains("Immediate Danger: 4"));
    }

    @Test
    @DisplayName("6. Evacuation stores children and elderly/vulnerable counts separately")
    void testEvacuationStoresChildrenAndElderlySeparately() {
        Zone zone = zoneRepository.findAll().getFirst();

        EvacuationRequest evac = new EvacuationRequest();
        evac.setZone(zone);
        evac.setChildren(3);
        evac.setElderly(4);
        evac.setPreferredDestination("Community Shelter B");

        EvacuationRequest saved = emergencyRequestRepository.save(evac);
        EvacuationRequest reloaded = (EvacuationRequest) emergencyRequestRepository.findById(saved.getRequestId()).orElseThrow();

        assertEquals(3, reloaded.getChildren(), "Children count must be stored independently");
        assertEquals(4, reloaded.getElderly(), "Elderly count must be stored independently");
        assertEquals(7, reloaded.getPeopleAffected());
        assertEquals("Community Shelter B", reloaded.getPreferredDestination());
    }

    @Test
    @DisplayName("7. Food, water, and medical quantities are not mixed")
    void testFoodWaterAndMedicalQuantitiesNotMixed() {
        Zone zone = zoneRepository.findAll().getFirst();

        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(zone.getZoneId());
        report.setSelectedTypes(Set.of(RequestType.FOOD, RequestType.WATER, RequestType.MEDICAL));
        report.setFoodDetails(new FoodNeedDTO(20, 8, "Halal"));
        report.setWaterDetails(new WaterNeedDTO(75.5));
        report.setMedicalDetails(new MedicalNeedDTO(1, 3, 4, "Insulin"));

        ReportSubmissionResponseDTO response = reportingService.submitReport(report);
        List<EmergencyRequest> requests = reportingService.getRequestsByCorrelationId(response.getCorrelationId());
        assertEquals(3, requests.size());

        FoodRequest food = requests.stream().filter(r -> r instanceof FoodRequest).map(r -> (FoodRequest) r).findFirst().orElseThrow();
        WaterRequest water = requests.stream().filter(r -> r instanceof WaterRequest).map(r -> (WaterRequest) r).findFirst().orElseThrow();
        MedicalRequest med = requests.stream().filter(r -> r instanceof MedicalRequest).map(r -> (MedicalRequest) r).findFirst().orElseThrow();

        assertEquals(20, food.getFoodPacketsRequired(), "Food packets must remain distinct");
        assertEquals(75.5, water.getWaterLitresRequired(), "Water litres must remain distinct");
        assertEquals(4, med.getMedicalKitsRequired(), "Medical kits must remain distinct");
        assertEquals(1, med.getCriticalPatients());
        assertEquals(3, med.getPatients());
    }

    @Test
    @DisplayName("8. Negative counts and invalid numeric values are rejected by the backend")
    void testNegativeCountsAndInvalidNumericValuesRejected() {
        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(1);
        report.setSelectedTypes(Set.of(RequestType.MEDICAL, RequestType.RESCUE, RequestType.EVACUATION, RequestType.FOOD, RequestType.WATER));

        report.setMedicalDetails(new MedicalNeedDTO(-1, -2, -1, "None"));
        report.setRescueDetails(new RescueNeedDTO(-5, AccessDifficulty.UNKNOWN, "Hazard"));
        report.setEvacuationDetails(new EvacuationNeedDTO(-3, -4, "Destination"));
        report.setFoodDetails(new FoodNeedDTO(-10, -5, "None"));
        report.setWaterDetails(new WaterNeedDTO(-10.0));

        ValidationException ex = assertThrows(ValidationException.class, () -> requestValidator.validate(report));
        assertTrue(ex.getFieldErrors().containsKey("medicalDetails.criticalPatients"));
        assertTrue(ex.getFieldErrors().containsKey("medicalDetails.patients"));
        assertTrue(ex.getFieldErrors().containsKey("medicalDetails.medicalKitsRequired"));
        assertTrue(ex.getFieldErrors().containsKey("rescueDetails.peopleInImmediateDanger"));
        assertTrue(ex.getFieldErrors().containsKey("evacuationDetails.children"));
        assertTrue(ex.getFieldErrors().containsKey("evacuationDetails.elderly"));
        assertTrue(ex.getFieldErrors().containsKey("foodDetails.foodPacketsRequired"));
        assertTrue(ex.getFieldErrors().containsKey("foodDetails.hoursSinceLastMeal"));
        assertTrue(ex.getFieldErrors().containsKey("waterDetails.waterLitresRequired"));
    }

    @Test
    @DisplayName("9. Multi-need reporting continues to work correctly")
    void testMultiNeedReportingAtomic() {
        Zone zone = zoneRepository.findAll().getFirst();

        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(zone.getZoneId());
        report.setDescription("Basement flooded with trapped residents");
        report.setSelectedTypes(Set.of(RequestType.RESCUE, RequestType.MEDICAL));
        report.setRescueDetails(new RescueNeedDTO(2, AccessDifficulty.BLOCKED, "Debris"));
        report.setMedicalDetails(new MedicalNeedDTO(1, 1, 2, "Hypothermia"));

        ReportSubmissionResponseDTO response = reportingService.submitReport(report);
        assertNotNull(response.getCorrelationId());
        assertEquals(2, response.getTotalRequestsCreated());

        List<EmergencyRequest> saved = reportingService.getRequestsByCorrelationId(response.getCorrelationId());
        assertEquals(2, saved.size());
        assertTrue(saved.stream().anyMatch(r -> r instanceof RescueRequest));
        assertTrue(saved.stream().anyMatch(r -> r instanceof MedicalRequest));
    }

    @Test
    @DisplayName("10. Unselected categories do not create unintended requests")
    void testUnselectedCategoriesDoNotCreateRequests() {
        Zone zone = zoneRepository.findAll().getFirst();

        EmergencyReportDTO report = new EmergencyReportDTO();
        report.setZoneId(zone.getZoneId());
        report.setSelectedTypes(Set.of(RequestType.RESCUE));
        report.setRescueDetails(new RescueNeedDTO(3, AccessDifficulty.EASY, null));

        ReportSubmissionResponseDTO response = reportingService.submitReport(report);
        assertEquals(1, response.getTotalRequestsCreated());

        List<EmergencyRequest> saved = reportingService.getRequestsByCorrelationId(response.getCorrelationId());
        assertEquals(1, saved.size());
        assertTrue(saved.getFirst() instanceof RescueRequest);
        assertFalse(saved.stream().anyMatch(r -> r instanceof MedicalRequest));
        assertFalse(saved.stream().anyMatch(r -> r instanceof FoodRequest));
        assertFalse(saved.stream().anyMatch(r -> r instanceof WaterRequest));
        assertFalse(saved.stream().anyMatch(r -> r instanceof EvacuationRequest));
    }

    @Test
    @DisplayName("Zone entity enforces population >= 0, finite non-negative waterLevel, and defensive requests list")
    void testZoneValidationAndEncapsulation() {
        Zone zone = new Zone("Test Quarantine Zone", "MEDIUM");

        // 1. Valid assignments
        zone.setPopulation(5000);
        zone.setWaterLevel(1.85);
        assertEquals(5000, zone.getPopulation());
        assertEquals(1.85, zone.getWaterLevel());

        // Population 0 is valid (evacuated / uninhabited)
        zone.setPopulation(0);
        assertEquals(0, zone.getPopulation());

        // 2. Population < 0 must be rejected
        IllegalArgumentException popEx = assertThrows(IllegalArgumentException.class, () -> zone.setPopulation(-10));
        assertTrue(popEx.getMessage().contains("Population cannot be negative"));

        // 3. Water level validation: negative, NaN, and Infinity must be rejected
        assertThrows(IllegalArgumentException.class, () -> zone.setWaterLevel(-0.1));
        assertThrows(IllegalArgumentException.class, () -> zone.setWaterLevel(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> zone.setWaterLevel(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> zone.setWaterLevel(Double.NEGATIVE_INFINITY));

        // 4. In-memory OOP encapsulation: addRequest() and defensive unmodifiable list
        MedicalRequest req1 = new MedicalRequest();
        zone.addRequest(req1);
        assertEquals(1, zone.getRequests().size());
        assertEquals(zone, req1.getZone());

        // Prevent duplicate addition of the same request instance
        zone.addRequest(req1);
        assertEquals(1, zone.getRequests().size());

        // Defensive view throws when attempted to mutate directly
        assertThrows(UnsupportedOperationException.class, () -> zone.getRequests().add(new FoodRequest()));
    }

    @Test
    @DisplayName("Persist and query all 5 polymorphic EmergencyRequest subtypes with exact specialized fields")
    void testAllFiveRequestSubtypesPersistence() {
        Zone zone = zoneRepository.findAll().getFirst();

        // 1. MedicalRequest
        MedicalRequest med = new MedicalRequest();
        med.setZone(zone);
        med.setDescription("Hospital clinic flooded; emergency medication and triage needed");
        med.setCriticalPatients(2);
        med.setPatients(2);
        med.setMedicalKitsRequired(5);
        med.setMedicalCondition("Hypothermia and insulin shortage");
        med.setImmediateDanger(true);

        MedicalRequest savedMed = emergencyRequestRepository.save(med);
        assertNotNull(savedMed.getRequestId());
        assertEquals(RequestType.MEDICAL, savedMed.getRequestType(), "Enum getter must return RequestType.MEDICAL");
        assertEquals("MEDICAL", savedMed.getRequestTypeLabel(), "Label method must return 'MEDICAL'");
        assertEquals(2, savedMed.getCriticalPatients());
        assertEquals(2, savedMed.getPatients());
        assertEquals(5, savedMed.getMedicalKitsRequired());
        assertEquals(RequestStatus.NEW, savedMed.getStatus());
        assertNull(savedMed.getSeverity(), "Severity must initially be unassigned (null)");
        assertFalse(savedMed.isReviewRequired(), "reviewRequired must default to false");
        assertNotNull(savedMed.getReportedAt(), "reportedAt must be system-generated");
        assertEquals(savedMed.getCreatedAt(), savedMed.getReportedAt(), "reportedAt must be compatible with createdAt");

        // 2. FoodRequest
        FoodRequest food = new FoodRequest();
        food.setZone(zone);
        food.setDescription("Community shelter running out of cooked meals");
        food.setFoodPacketsRequired(50);
        food.setHoursSinceLastMeal(14);
        food.setDietaryRestrictions("Vegetarian portions required");

        FoodRequest savedFood = emergencyRequestRepository.save(food);
        assertEquals(RequestType.FOOD, savedFood.getRequestType());
        assertEquals("FOOD", savedFood.getRequestTypeLabel());
        assertEquals(50, savedFood.getFoodPacketsRequired());
        assertEquals(14, savedFood.getHoursSinceLastMeal());

        // 3. WaterRequest
        WaterRequest water = new WaterRequest();
        water.setZone(zone);
        water.setDescription("Drinking water mains contaminated by floodwater");
        water.setWaterLitresRequired(120.5);

        WaterRequest savedWater = emergencyRequestRepository.save(water);
        assertEquals(RequestType.WATER, savedWater.getRequestType());
        assertEquals("WATER", savedWater.getRequestTypeLabel());
        assertEquals(120.5, savedWater.getWaterLitresRequired());

        // 4. RescueRequest
        RescueRequest rescue = new RescueRequest();
        rescue.setZone(zone);
        rescue.setDescription("Family trapped on upper roof of partially collapsed house");
        rescue.setPeopleInImmediateDanger(6);
        rescue.setAccessDifficulty(AccessDifficulty.DIFFICULT);
        rescue.setHazardDetails("Fast-moving current, downed power line nearby");

        RescueRequest savedRescue = emergencyRequestRepository.save(rescue);
        assertEquals(RequestType.RESCUE, savedRescue.getRequestType());
        assertEquals("RESCUE", savedRescue.getRequestTypeLabel());
        assertEquals(6, savedRescue.getPeopleInImmediateDanger());
        assertEquals(AccessDifficulty.DIFFICULT, savedRescue.getAccessDifficulty());
        assertTrue(savedRescue.isImmediateDanger());

        // 5. EvacuationRequest
        EvacuationRequest evac = new EvacuationRequest();
        evac.setZone(zone);
        evac.setDescription("Nursing home ground floor submerged; urgent evacuation required");
        evac.setChildren(0);
        evac.setElderly(8);
        evac.setPreferredDestination("High School Relief Shelter Gym");

        EvacuationRequest savedEvac = emergencyRequestRepository.save(evac);
        assertEquals(RequestType.EVACUATION, savedEvac.getRequestType());
        assertEquals("EVACUATION", savedEvac.getRequestTypeLabel());
        assertEquals(8, savedEvac.getElderly());
        assertEquals(0, savedEvac.getChildren());
        assertEquals("High School Relief Shelter Gym", savedEvac.getPreferredDestination());

        // Verify polymorphic querying via base repository
        List<EmergencyRequest> allRequests = emergencyRequestRepository.findAll();
        assertTrue(allRequests.size() >= 5, "All 5 subtypes should be retrievable from EmergencyRequestRepository");
    }

    @Test
    @DisplayName("RequestEvent audit log supports correlationId for multi-need reporting sessions")
    void testRequestEventWithCorrelationId() {
        RequestEvent event = new RequestEvent(
                101L,
                "SESSION-2026-X89",
                "SUBMISSION",
                null,
                RequestStatus.NEW.name(),
                "CITIZEN_REPORTER",
                "Emergency report with multiple needs submitted"
        );
        RequestEvent saved = historyRepository.save(event);
        assertNotNull(saved.getEventId());
        assertEquals("SESSION-2026-X89", saved.getCorrelationId());
        assertEquals("SUBMISSION", saved.getAction());
        assertNotNull(saved.getEventTimestamp());
    }
}

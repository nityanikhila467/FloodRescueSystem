package com.floodrescue.supply.gateway;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.RescueRequest;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DisplayName("Person 3: SupplyRequestGatewayAdapter Tests")
class SupplyRequestGatewayAdapterTest {

    @Autowired
    private SupplyRequestGateway supplyRequestGateway;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private HistoryRepository historyRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    private Zone zoneA;
    private Zone zoneB;

    @BeforeEach
    void setUp() {
        zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));
        zoneB = zoneRepository.findByZoneName("Zone B")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone B", "MEDIUM", 8000, 1.8)));
    }

    @AfterEach
    void tearDown() {
        // Remove only requests created for tests
        emergencyRequestRepository.findAll().stream()
                .filter(r -> "TEST_SUITE".equals(r.getCorrelationId()))
                .forEach(r -> {
                    historyRepository.findByRequestIdOrderByEventTimestampAsc(r.getRequestId()).forEach(historyRepository::delete);
                    emergencyRequestRepository.delete(r);
                });
    }

    private FoodRequest createFoodRequest(Zone zone, int packets, RequestStatus status, Severity severity) {
        FoodRequest req = new FoodRequest(packets, 6, "Standard Rations");
        req.setZone(zone);
        req.setStatus(status);
        req.setSeverity(severity);
        req.setCorrelationId("TEST_SUITE");
        return emergencyRequestRepository.save(req);
    }

    private WaterRequest createWaterRequest(Zone zone, double litres, RequestStatus status, Severity severity) {
        WaterRequest req = new WaterRequest(litres);
        req.setZone(zone);
        req.setStatus(status);
        req.setSeverity(severity);
        req.setCorrelationId("TEST_SUITE");
        return emergencyRequestRepository.save(req);
    }

    private MedicalRequest createMedicalRequest(Zone zone, int kits, RequestStatus status, Severity severity) {
        MedicalRequest req = new MedicalRequest(1, 2, kits, "Minor Injuries");
        req.setZone(zone);
        req.setStatus(status);
        req.setSeverity(severity);
        req.setCorrelationId("TEST_SUITE");
        return emergencyRequestRepository.save(req);
    }

    @Test
    @DisplayName("Read Eligible Food Requests: retrieves only valid food requests")
    void testGetEligibleFoodRequests() {
        FoodRequest eligible = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);
        FoodRequest resolved = createFoodRequest(zoneA, 50, RequestStatus.RESOLVED, Severity.MEDIUM);
        FoodRequest rejected = createFoodRequest(zoneA, 40, RequestStatus.REJECTED, Severity.LOW);

        List<FoodRequest> result = supplyRequestGateway.getEligibleFoodRequests();

        assertTrue(result.stream().anyMatch(r -> r.getRequestId().equals(eligible.getRequestId())));
        assertFalse(result.stream().anyMatch(r -> r.getRequestId().equals(resolved.getRequestId())));
        assertFalse(result.stream().anyMatch(r -> r.getRequestId().equals(rejected.getRequestId())));
    }

    @Test
    @DisplayName("Read Eligible Water Requests: retrieves only valid water requests")
    void testGetEligibleWaterRequests() {
        WaterRequest eligible = createWaterRequest(zoneB, 250.0, RequestStatus.QUEUED, Severity.CRITICAL);
        WaterRequest resolved = createWaterRequest(zoneB, 100.0, RequestStatus.RESOLVED, Severity.LOW);

        List<WaterRequest> result = supplyRequestGateway.getEligibleWaterRequests();

        assertTrue(result.stream().anyMatch(r -> r.getRequestId().equals(eligible.getRequestId())));
        assertFalse(result.stream().anyMatch(r -> r.getRequestId().equals(resolved.getRequestId())));
    }

    @Test
    @DisplayName("Read Eligible Medical Requests: retrieves only valid medical requests")
    void testGetEligibleMedicalRequests() {
        MedicalRequest eligible = createMedicalRequest(zoneA, 25, RequestStatus.QUEUED, Severity.CRITICAL);
        MedicalRequest resolved = createMedicalRequest(zoneA, 10, RequestStatus.RESOLVED, Severity.MEDIUM);

        List<MedicalRequest> result = supplyRequestGateway.getEligibleMedicalRequests();

        assertTrue(result.stream().anyMatch(r -> r.getRequestId().equals(eligible.getRequestId())));
        assertFalse(result.stream().anyMatch(r -> r.getRequestId().equals(resolved.getRequestId())));
    }

    @Test
    @DisplayName("Exclude Ineligible Requests: excludes RESCUE and unassessed review-required requests")
    void testExcludeIneligibleRequests() {
        // Tactical Rescue request is NOT a supply delivery request
        RescueRequest rescue = new RescueRequest(5, com.floodrescue.model.enums.AccessDifficulty.DIFFICULT, "High water level");
        rescue.setZone(zoneA);
        rescue.setStatus(RequestStatus.QUEUED);
        rescue.setSeverity(Severity.CRITICAL);
        rescue.setCorrelationId("TEST_SUITE");
        RescueRequest savedRescue = emergencyRequestRepository.save(rescue);

        assertFalse(supplyRequestGateway.isEligibleSupplyRequest(savedRescue));

        // NEW unassessed request with reviewRequired=true is ineligible until reviewed
        FoodRequest unassessed = createFoodRequest(zoneA, 60, RequestStatus.NEW, null);
        unassessed.setReviewRequired(true);
        emergencyRequestRepository.save(unassessed);

        assertFalse(supplyRequestGateway.isEligibleSupplyRequest(unassessed));
    }

    @Test
    @DisplayName("Preserve Canonical IDs: getRequestById retrieves exact canonical request")
    void testGetRequestById() {
        FoodRequest req = createFoodRequest(zoneA, 75, RequestStatus.QUEUED, Severity.HIGH);

        Optional<EmergencyRequest> found = supplyRequestGateway.getRequestById(req.getRequestId());
        assertTrue(found.isPresent());
        assertEquals(req.getRequestId(), found.get().getRequestId());
        assertEquals(zoneA.getZoneName(), found.get().getZoneName());
        assertEquals(Severity.HIGH, found.get().getSeverity());
    }

    @Test
    @DisplayName("Extract Canonical Quantities & Types: matches subtype authoritative fields")
    void testExtractQuantitiesAndTypes() {
        FoodRequest food = createFoodRequest(zoneA, 120, RequestStatus.QUEUED, Severity.HIGH);
        WaterRequest water = createWaterRequest(zoneA, 350.5, RequestStatus.QUEUED, Severity.MEDIUM);
        MedicalRequest medical = createMedicalRequest(zoneA, 15, RequestStatus.QUEUED, Severity.CRITICAL);

        assertEquals(120.0, supplyRequestGateway.getCanonicalRequiredQuantity(food));
        assertEquals(SupplyItemType.FOOD_RATIONS, supplyRequestGateway.getSupplyItemType(food));

        assertEquals(350.5, supplyRequestGateway.getCanonicalRequiredQuantity(water));
        assertEquals(SupplyItemType.POTABLE_WATER, supplyRequestGateway.getSupplyItemType(water));

        assertEquals(15.0, supplyRequestGateway.getCanonicalRequiredQuantity(medical));
        assertEquals(SupplyItemType.MEDICAL_KIT, supplyRequestGateway.getSupplyItemType(medical));
    }

    @Test
    @DisplayName("Group By Zone: groups eligible requests by their canonical zone")
    void testGroupEligibleRequestsByZone() {
        FoodRequest reqA = createFoodRequest(zoneA, 50, RequestStatus.QUEUED, Severity.HIGH);
        WaterRequest reqB = createWaterRequest(zoneB, 200.0, RequestStatus.QUEUED, Severity.HIGH);

        Map<Zone, List<EmergencyRequest>> grouped = supplyRequestGateway.getEligibleRequestsGroupedByZone();

        assertNotNull(grouped);
        boolean foundZoneA = grouped.keySet().stream().anyMatch(z -> z.getZoneName().equals("Zone A"));
        boolean foundZoneB = grouped.keySet().stream().anyMatch(z -> z.getZoneName().equals("Zone B"));
        assertTrue(foundZoneA);
        assertTrue(foundZoneB);
    }

    @Test
    @DisplayName("Transition Status & Audit Trail: records status change in history repository")
    void testTransitionRequestStatusWithAuditTrail() {
        FoodRequest req = createFoodRequest(zoneA, 100, RequestStatus.QUEUED, Severity.HIGH);

        boolean success = supplyRequestGateway.transitionRequestStatus(
                req.getRequestId(), RequestStatus.ASSIGNED, "LOGISTICS_OPERATOR", "Assigned to test plan");

        assertTrue(success);

        // Verify status in repository
        EmergencyRequest updated = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.ASSIGNED, updated.getStatus());

        // Verify audit event
        List<RequestEvent> events = historyRepository.findByRequestIdOrderByEventTimestampAsc(req.getRequestId());
        assertFalse(events.isEmpty());
        RequestEvent lastEvent = events.get(events.size() - 1);
        assertEquals("STATUS_CHANGE", lastEvent.getAction());
        assertEquals("QUEUED", lastEvent.getOldStatus());
        assertEquals("ASSIGNED", lastEvent.getNewStatus());
        assertEquals("LOGISTICS_OPERATOR", lastEvent.getActor());
    }

    @Test
    @DisplayName("Record Audit Event: records informational event preserving canonical status")
    void testRecordRequestAuditEventPreservesStatus() {
        FoodRequest req = createFoodRequest(zoneA, 80, RequestStatus.QUEUED, Severity.HIGH);

        boolean success = supplyRequestGateway.recordRequestAuditEvent(
                req.getRequestId(), "SUPPLIES_RESERVED", "LOGISTICS_OPERATOR", "Reserved 80 packets under Plan #10");

        assertTrue(success);

        // Verify status remains unchanged in repository
        EmergencyRequest inDb = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, inDb.getStatus(), "Status must remain QUEUED");

        // Verify audit event in history repository
        List<RequestEvent> events = historyRepository.findByRequestIdOrderByEventTimestampAsc(req.getRequestId());
        assertFalse(events.isEmpty());
        RequestEvent lastEvent = events.get(events.size() - 1);
        assertEquals("SUPPLIES_RESERVED", lastEvent.getAction());
        assertEquals("QUEUED", lastEvent.getOldStatus());
        assertEquals("QUEUED", lastEvent.getNewStatus());
        assertEquals("LOGISTICS_OPERATOR", lastEvent.getActor());
        assertEquals("Reserved 80 packets under Plan #10", lastEvent.getDetails());
    }
}

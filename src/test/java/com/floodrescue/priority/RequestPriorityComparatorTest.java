package com.floodrescue.priority;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.EvacuationRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.RescueRequest;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestPriorityComparatorTest {

    private RequestPriorityComparator comparator;

    @BeforeEach
    void setUp() {
        comparator = new RequestPriorityComparator();
    }

    private MedicalRequest createRequest(Long id, Severity severity, boolean danger, LocalDateTime time) {
        MedicalRequest req = new MedicalRequest();
        req.setRequestId(id);
        req.setSeverity(severity);
        req.setImmediateDanger(danger);
        req.setCreatedAt(time);
        req.setStatus(RequestStatus.QUEUED);
        return req;
    }

    @Test
    @DisplayName("Tier 1: Severity ordering is CRITICAL > HIGH > MEDIUM > LOW")
    void testSeverityOrdering() {
        LocalDateTime baseTime = LocalDateTime.of(2026, 10, 25, 10, 0);

        EmergencyRequest rLow = createRequest(1L, Severity.LOW, false, baseTime);
        EmergencyRequest rMed = createRequest(2L, Severity.MEDIUM, false, baseTime);
        EmergencyRequest rHigh = createRequest(3L, Severity.HIGH, false, baseTime);
        EmergencyRequest rCrit = createRequest(4L, Severity.CRITICAL, false, baseTime);

        List<EmergencyRequest> list = new ArrayList<>(List.of(rLow, rMed, rHigh, rCrit));
        list.sort(comparator);

        assertEquals(List.of(rCrit, rHigh, rMed, rLow), list,
                "Requests must be ordered CRITICAL, HIGH, MEDIUM, LOW");
    }

    @Test
    @DisplayName("Tier 2: Immediate danger tie-breaker prioritizes danger=true before danger=false")
    void testImmediateDangerTieBreaker() {
        LocalDateTime baseTime = LocalDateTime.of(2026, 10, 25, 10, 0);

        EmergencyRequest noDanger = createRequest(10L, Severity.HIGH, false, baseTime);
        EmergencyRequest inDanger = createRequest(11L, Severity.HIGH, true, baseTime);

        // inDanger should compare smaller (higher priority) than noDanger
        assertTrue(comparator.compare(inDanger, noDanger) < 0,
                "Immediate danger true must precede immediate danger false when severity is equal");
        assertTrue(comparator.compare(noDanger, inDanger) > 0);

        List<EmergencyRequest> list = new ArrayList<>(List.of(noDanger, inDanger));
        list.sort(comparator);
        assertEquals(List.of(inDanger, noDanger), list);
    }

    @Test
    @DisplayName("Tier 3: Timestamp tie-breaker prioritizes earlier reportedAt timestamp")
    void testReportTimestampTieBreaker() {
        LocalDateTime early = LocalDateTime.of(2026, 10, 25, 10, 0, 0);
        LocalDateTime late = LocalDateTime.of(2026, 10, 25, 10, 15, 0);

        EmergencyRequest rEarly = createRequest(20L, Severity.MEDIUM, true, early);
        EmergencyRequest rLate = createRequest(21L, Severity.MEDIUM, true, late);

        assertTrue(comparator.compare(rEarly, rLate) < 0,
                "Earlier report time must precede later report time when severity and danger are equal");
        assertTrue(comparator.compare(rLate, rEarly) > 0);

        List<EmergencyRequest> list = new ArrayList<>(List.of(rLate, rEarly));
        list.sort(comparator);
        assertEquals(List.of(rEarly, rLate), list);
    }

    @Test
    @DisplayName("Tier 4: Request ID tie-breaker prioritizes lower requestId (final deterministic tie-breaker)")
    void testRequestIdTieBreaker() {
        LocalDateTime sameTime = LocalDateTime.of(2026, 10, 25, 10, 0, 0);

        EmergencyRequest r1 = createRequest(100L, Severity.CRITICAL, true, sameTime);
        EmergencyRequest r2 = createRequest(200L, Severity.CRITICAL, true, sameTime);

        assertTrue(comparator.compare(r1, r2) < 0,
                "Lower request ID must precede higher request ID on complete ties");
        assertTrue(comparator.compare(r2, r1) > 0);

        List<EmergencyRequest> list = new ArrayList<>(List.of(r2, r1));
        list.sort(comparator);
        assertEquals(List.of(r1, r2), list);
    }

    @Test
    @DisplayName("Cross-Subtype comparison evaluates all 5 subtypes purely on common metadata without quantity bias")
    void testCrossSubtypeComparison() {
        LocalDateTime time = LocalDateTime.of(2026, 10, 25, 10, 0, 0);

        MedicalRequest med = new MedicalRequest();
        med.setRequestId(1L);
        med.setSeverity(Severity.MEDIUM);
        med.setImmediateDanger(false);
        med.setCreatedAt(time);
        med.setCriticalPatients(10); // Large subtype quantity should NOT bias generic priority

        FoodRequest food = new FoodRequest();
        food.setRequestId(2L);
        food.setSeverity(Severity.HIGH);
        food.setImmediateDanger(false);
        food.setCreatedAt(time);
        food.setFoodPacketsRequired(500);

        WaterRequest water = new WaterRequest();
        water.setRequestId(3L);
        water.setSeverity(Severity.CRITICAL);
        water.setImmediateDanger(true);
        water.setCreatedAt(time);
        water.setWaterLitresRequired(1000.0);

        RescueRequest rescue = new RescueRequest();
        rescue.setRequestId(4L);
        rescue.setSeverity(Severity.HIGH);
        rescue.setImmediateDanger(true);
        rescue.setCreatedAt(time);

        EvacuationRequest evac = new EvacuationRequest();
        evac.setRequestId(5L);
        evac.setSeverity(Severity.LOW);
        evac.setImmediateDanger(false);
        evac.setCreatedAt(time);

        List<EmergencyRequest> requests = new ArrayList<>(List.of(med, food, water, rescue, evac));
        requests.sort(comparator);

        // Expected Order:
        // 1. Water (CRITICAL, danger=true, ID 3)
        // 2. Rescue (HIGH, danger=true, ID 4)
        // 3. Food (HIGH, danger=false, ID 2)
        // 4. Medical (MEDIUM, danger=false, ID 1)
        // 5. Evacuation (LOW, danger=false, ID 5)
        assertEquals(List.of(water, rescue, food, med, evac), requests);
    }

    @Test
    @DisplayName("Missing timestamp handling: valid timestamp precedes null timestamp; null timestamps tie-break on ID")
    void testMissingTimestampHandling() {
        LocalDateTime time = LocalDateTime.of(2026, 10, 25, 10, 0, 0);

        EmergencyRequest rWithTime = createRequest(50L, Severity.HIGH, false, time);
        EmergencyRequest rNoTime1 = createRequest(60L, Severity.HIGH, false, null);
        EmergencyRequest rNoTime2 = createRequest(70L, Severity.HIGH, false, null);

        // Non-null timestamp precedes null timestamp
        assertTrue(comparator.compare(rWithTime, rNoTime1) < 0);
        assertTrue(comparator.compare(rNoTime1, rWithTime) > 0);

        // Both timestamps null: tie-breaks deterministically on request ID
        assertTrue(comparator.compare(rNoTime1, rNoTime2) < 0);
        assertTrue(comparator.compare(rNoTime2, rNoTime1) > 0);
    }

    @Test
    @DisplayName("Missing request ID handling: non-null ID precedes null ID; two null IDs fallback to identity hash code")
    void testMissingRequestIdHandling() {
        LocalDateTime time = LocalDateTime.of(2026, 10, 25, 10, 0, 0);

        EmergencyRequest rWithId = createRequest(10L, Severity.HIGH, false, time);
        EmergencyRequest rNoId = createRequest(null, Severity.HIGH, false, time);

        assertTrue(comparator.compare(rWithId, rNoId) < 0);
        assertTrue(comparator.compare(rNoId, rWithId) > 0);

        // Reflexivity for null ID object
        assertEquals(0, comparator.compare(rNoId, rNoId));
    }

    @Test
    @DisplayName("Null severity handling: assigned severity precedes unassigned severity")
    void testNullSeverityHandling() {
        LocalDateTime time = LocalDateTime.of(2026, 10, 25, 10, 0, 0);

        EmergencyRequest rAssigned = createRequest(1L, Severity.LOW, false, time);
        EmergencyRequest rUnassigned = createRequest(2L, null, false, time);

        assertTrue(comparator.compare(rAssigned, rUnassigned) < 0,
                "Assigned severity must take precedence over unassigned severity");
        assertTrue(comparator.compare(rUnassigned, rAssigned) > 0);
    }

    @Test
    @DisplayName("Comparator satisfies reflexivity and anti-symmetry")
    void testReflexivityAndAntiSymmetry() {
        LocalDateTime time = LocalDateTime.of(2026, 10, 25, 10, 0, 0);
        EmergencyRequest r1 = createRequest(1L, Severity.HIGH, true, time);
        EmergencyRequest r2 = createRequest(2L, Severity.HIGH, false, time);

        // Reflexivity
        assertEquals(0, comparator.compare(r1, r1));
        assertEquals(0, comparator.compare(r2, r2));

        // Anti-symmetry: sgn(compare(x, y)) == -sgn(compare(y, x))
        int comp12 = comparator.compare(r1, r2);
        int comp21 = comparator.compare(r2, r1);
        assertEquals(Integer.signum(comp12), -Integer.signum(comp21));
    }

    @Test
    @DisplayName("Sustenance tie-breaker: 48-hour food request ranks above 0-hour food request, even when 0-hour has more packets and was reported earlier")
    void testFoodHoursSinceLastMealRanksAboveZeroHoursEvenWithMorePacketsAndReportedEarlier() {
        LocalDateTime earlyReportTime = LocalDateTime.of(2026, 10, 25, 8, 0, 0);
        LocalDateTime laterReportTime = LocalDateTime.of(2026, 10, 25, 11, 30, 0);

        // 0-hour food request: 1000 packets, reported earlier (08:00), lower ID
        FoodRequest req0h = new FoodRequest();
        req0h.setRequestId(10L);
        req0h.setSeverity(Severity.HIGH);
        req0h.setImmediateDanger(false);
        req0h.setFoodPacketsRequired(1000);
        req0h.setHoursSinceLastMeal(0);
        req0h.setCreatedAt(earlyReportTime);

        // 48-hour food request: 5 packets, reported later (11:30), higher ID
        FoodRequest req48h = new FoodRequest();
        req48h.setRequestId(20L);
        req48h.setSeverity(Severity.HIGH);
        req48h.setImmediateDanger(false);
        req48h.setFoodPacketsRequired(5);
        req48h.setHoursSinceLastMeal(48);
        req48h.setCreatedAt(laterReportTime);

        // 48-hour request must compare smaller (higher priority) than 0-hour request
        assertTrue(comparator.compare(req48h, req0h) < 0,
                "48-hour food request must rank above 0-hour food request even with fewer packets and later report timestamp");
        assertTrue(comparator.compare(req0h, req48h) > 0);

        List<EmergencyRequest> list = new ArrayList<>(List.of(req0h, req48h));
        list.sort(comparator);
        assertEquals(List.of(req48h, req0h), list,
                "List sort must place 48-hour food request ahead of 0-hour food request");
    }

    @Test
    @DisplayName("Severity remains primary factor over hours since last meal")
    void testSeverityRemainsPrimaryFactorOverFoodHours() {
        LocalDateTime time = LocalDateTime.of(2026, 10, 25, 10, 0, 0);

        FoodRequest reqCrit0h = new FoodRequest();
        reqCrit0h.setRequestId(101L);
        reqCrit0h.setSeverity(Severity.CRITICAL);
        reqCrit0h.setImmediateDanger(false);
        reqCrit0h.setHoursSinceLastMeal(0);
        reqCrit0h.setCreatedAt(time);

        FoodRequest reqHigh48h = new FoodRequest();
        reqHigh48h.setRequestId(102L);
        reqHigh48h.setSeverity(Severity.HIGH);
        reqHigh48h.setImmediateDanger(false);
        reqHigh48h.setHoursSinceLastMeal(48);
        reqHigh48h.setCreatedAt(time);

        assertTrue(comparator.compare(reqCrit0h, reqHigh48h) < 0,
                "CRITICAL request must rank above HIGH request regardless of hours since last meal");
    }

    @Test
    @DisplayName("Same severity and same food hours falls back to earlier timestamp and request ID")
    void testEqualFoodHoursFallsBackToTimestampAndId() {
        LocalDateTime early = LocalDateTime.of(2026, 10, 25, 8, 0, 0);
        LocalDateTime late = LocalDateTime.of(2026, 10, 25, 10, 0, 0);

        FoodRequest f1 = new FoodRequest();
        f1.setRequestId(201L);
        f1.setSeverity(Severity.MEDIUM);
        f1.setImmediateDanger(false);
        f1.setHoursSinceLastMeal(24);
        f1.setCreatedAt(early);

        FoodRequest f2 = new FoodRequest();
        f2.setRequestId(202L);
        f2.setSeverity(Severity.MEDIUM);
        f2.setImmediateDanger(false);
        f2.setHoursSinceLastMeal(24);
        f2.setCreatedAt(late);

        assertTrue(comparator.compare(f1, f2) < 0,
                "Earlier reported food request must rank ahead when severity and hours are identical");
    }
}

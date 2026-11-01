package com.floodrescue.priority;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.RescueRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.AccessDifficulty;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.ZoneRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class PriorityManagerTest {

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
        testZone = zoneRepository.findAll().getFirst();
        assertNotNull(testZone);
    }

    private FoodRequest createPersistedRequest(Severity severity, RequestStatus status, boolean danger, boolean reviewRequired) {
        FoodRequest req = new FoodRequest();
        req.setZone(testZone);
        req.setPeopleAffected(4);
        req.setDescription("Test priority request");
        req.setSeverity(severity);
        req.setStatus(status);
        req.setImmediateDanger(danger);
        req.setReviewRequired(reviewRequired);
        req.setFoodPacketsRequired(10);
        req.setHoursSinceLastMeal(5);
        return emergencyRequestRepository.save(req);
    }

    @Test
    @DisplayName("Deterministic ordering: CRITICAL > HIGH > MEDIUM > LOW when enqueued and polled")
    void testEnqueueAndPeekSeverityOrder() {
        FoodRequest reqLow = createPersistedRequest(Severity.LOW, RequestStatus.QUEUED, false, false);
        FoodRequest reqHigh = createPersistedRequest(Severity.HIGH, RequestStatus.QUEUED, false, false);
        FoodRequest reqCrit = createPersistedRequest(Severity.CRITICAL, RequestStatus.QUEUED, false, false);
        FoodRequest reqMed = createPersistedRequest(Severity.MEDIUM, RequestStatus.QUEUED, false, false);

        assertTrue(priorityManager.enqueue(reqLow));
        assertTrue(priorityManager.enqueue(reqHigh));
        assertTrue(priorityManager.enqueue(reqCrit));
        assertTrue(priorityManager.enqueue(reqMed));

        assertEquals(4, priorityManager.getQueueSize());

        // Peek must return highest priority without removing
        Optional<EmergencyRequest> peeked = priorityManager.peek();
        assertTrue(peeked.isPresent());
        assertEquals(reqCrit.getRequestId(), peeked.get().getRequestId());

        // Polling must dequeue in exact priority order
        assertEquals(reqCrit.getRequestId(), priorityManager.poll().orElseThrow().getRequestId());
        assertEquals(reqHigh.getRequestId(), priorityManager.poll().orElseThrow().getRequestId());
        assertEquals(reqMed.getRequestId(), priorityManager.poll().orElseThrow().getRequestId());
        assertEquals(reqLow.getRequestId(), priorityManager.poll().orElseThrow().getRequestId());

        assertEquals(0, priorityManager.getQueueSize());
        assertTrue(priorityManager.peek().isEmpty());
    }

    @Test
    @DisplayName("Null severity requests are excluded from the queue and rejected by isEligible")
    void testNullSeverityExcluded() {
        FoodRequest reqNullSev = createPersistedRequest(null, RequestStatus.QUEUED, false, false);

        assertFalse(priorityManager.isEligible(reqNullSev), "Null severity request must not be eligible");
        assertFalse(priorityManager.enqueue(reqNullSev), "Enqueue must reject null severity request");
        assertEquals(0, priorityManager.getQueueSize());
    }

    @Test
    @DisplayName("Lifecycle status eligibility: only QUEUED status is eligible; all other statuses are rejected")
    void testStatusEligibility() {
        // QUEUED is eligible
        FoodRequest queuedReq = createPersistedRequest(Severity.HIGH, RequestStatus.QUEUED, false, false);
        assertTrue(priorityManager.isEligible(queuedReq));
        assertTrue(priorityManager.enqueue(queuedReq));

        // NEW is ineligible
        FoodRequest newReq = createPersistedRequest(Severity.HIGH, RequestStatus.NEW, false, false);
        assertFalse(priorityManager.isEligible(newReq));
        assertFalse(priorityManager.enqueue(newReq));

        // WAITING_FOR_RESOURCES is ineligible
        FoodRequest waitReq = createPersistedRequest(Severity.HIGH, RequestStatus.WAITING_FOR_RESOURCES, false, false);
        assertFalse(priorityManager.isEligible(waitReq));
        assertFalse(priorityManager.enqueue(waitReq));

        // ASSIGNED is ineligible
        FoodRequest assignedReq = createPersistedRequest(Severity.HIGH, RequestStatus.ASSIGNED, false, false);
        assertFalse(priorityManager.isEligible(assignedReq));
        assertFalse(priorityManager.enqueue(assignedReq));

        // IN_PROGRESS is ineligible
        FoodRequest inProgressReq = createPersistedRequest(Severity.HIGH, RequestStatus.IN_PROGRESS, false, false);
        assertFalse(priorityManager.isEligible(inProgressReq));
        assertFalse(priorityManager.enqueue(inProgressReq));

        // RESOLVED is ineligible
        FoodRequest resolvedReq = createPersistedRequest(Severity.HIGH, RequestStatus.RESOLVED, false, false);
        assertFalse(priorityManager.isEligible(resolvedReq));
        assertFalse(priorityManager.enqueue(resolvedReq));

        // REJECTED is ineligible
        FoodRequest rejectedReq = createPersistedRequest(Severity.HIGH, RequestStatus.REJECTED, false, false);
        assertFalse(priorityManager.isEligible(rejectedReq));
        assertFalse(priorityManager.enqueue(rejectedReq));

        // reviewRequired=true is ineligible
        FoodRequest reviewReq = createPersistedRequest(Severity.HIGH, RequestStatus.QUEUED, false, true);
        assertFalse(priorityManager.isEligible(reviewReq));
        assertFalse(priorityManager.enqueue(reviewReq));

        // Unpersisted request (requestId == null) is ineligible
        FoodRequest transientReq = new FoodRequest();
        transientReq.setSeverity(Severity.HIGH);
        transientReq.setStatus(RequestStatus.QUEUED);
        assertFalse(priorityManager.isEligible(transientReq));
        assertFalse(priorityManager.enqueue(transientReq));

        assertEquals(1, priorityManager.getQueueSize(), "Only the single QUEUED request should be in the queue");
    }

    @Test
    @DisplayName("Duplicate request IDs are strictly prevented from entering the queue")
    void testDuplicateIdPrevention() {
        FoodRequest req1 = createPersistedRequest(Severity.HIGH, RequestStatus.QUEUED, false, false);

        // First enqueue succeeds
        assertTrue(priorityManager.enqueue(req1));
        assertEquals(1, priorityManager.getQueueSize());

        // Second enqueue of identical instance returns false
        assertFalse(priorityManager.enqueue(req1));
        assertEquals(1, priorityManager.getQueueSize());

        // Enqueue of a distinct object instance sharing the same requestId returns false
        FoodRequest reqDuplicateId = new FoodRequest();
        reqDuplicateId.setRequestId(req1.getRequestId());
        reqDuplicateId.setSeverity(Severity.CRITICAL);
        reqDuplicateId.setStatus(RequestStatus.QUEUED);
        reqDuplicateId.setCreatedAt(req1.getCreatedAt());

        assertFalse(priorityManager.enqueue(reqDuplicateId), "Must not allow duplicate requestId in queue");
        assertEquals(1, priorityManager.getQueueSize());
    }

    @Test
    @DisplayName("Explicit lifecycle transition: ASSESSED request transitions to QUEUED and enters queue")
    void testTransitionToQueuedAndEnqueue() {
        FoodRequest assessedReq = createPersistedRequest(Severity.HIGH, RequestStatus.ASSESSED, false, false);

        // ASSESSED request cannot directly enter queue via enqueue()
        assertFalse(priorityManager.enqueue(assessedReq));

        // Transition helper explicitly updates status and enqueues
        assertTrue(priorityManager.transitionToQueuedAndEnqueue(assessedReq));
        assertEquals(1, priorityManager.getQueueSize());

        // Verify entity in repository was updated to QUEUED
        EmergencyRequest dbRequest = emergencyRequestRepository.findById(assessedReq.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, dbRequest.getStatus());

        // Attempting to transition a non-ASSESSED or unassessed request fails
        FoodRequest newReq = createPersistedRequest(null, RequestStatus.NEW, false, false);
        assertFalse(priorityManager.transitionToQueuedAndEnqueue(newReq));
    }

    @Test
    @DisplayName("Transaction rollback: if enqueue is rejected, transitionToQueuedAndEnqueue rolls back and leaves status ASSESSED in database")
    void testTransitionRollbackWhenEnqueueFails() {
        // Create an ASSESSED request in the database
        FoodRequest assessedReq = createPersistedRequest(Severity.HIGH, RequestStatus.ASSESSED, false, false);
        Long targetId = assessedReq.getRequestId();

        // Pre-occupy the in-memory queue with an entry having targetId to simulate a duplicate ID collision
        FoodRequest existingQueued = new FoodRequest();
        existingQueued.setRequestId(targetId);
        existingQueued.setSeverity(Severity.MEDIUM);
        existingQueued.setStatus(RequestStatus.QUEUED);
        assertTrue(priorityManager.enqueue(existingQueued));
        assertEquals(1, priorityManager.getQueueSize());

        // Attempting to transition and enqueue assessedReq should trigger enqueue rejection and throw IllegalStateException
        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> priorityManager.transitionToQueuedAndEnqueue(assessedReq));
        assertTrue(thrown.getMessage().contains("Failed to enqueue request in priority queue"));

        // Verify database state: transaction MUST have rolled back, preserving ASSESSED status
        EmergencyRequest dbRequest = emergencyRequestRepository.findById(targetId).orElseThrow();
        assertEquals(RequestStatus.ASSESSED, dbRequest.getStatus(),
                "Database status must remain ASSESSED due to transaction rollback; QUEUED status must not be committed");
    }

    @Test
    @DisplayName("Dynamic reprioritization: reheapifies queue when severity or immediate danger changes")
    void testDynamicReorderingOnSeverityChange() {
        FoodRequest reqA = createPersistedRequest(Severity.MEDIUM, RequestStatus.QUEUED, false, false);
        FoodRequest reqB = createPersistedRequest(Severity.HIGH, RequestStatus.QUEUED, false, false);

        assertTrue(priorityManager.enqueue(reqA));
        assertTrue(priorityManager.enqueue(reqB));

        // reqB (HIGH) should initially be at the head
        assertEquals(reqB.getRequestId(), priorityManager.peek().orElseThrow().getRequestId());

        // Elevate reqA from MEDIUM to CRITICAL in database and call reorder
        reqA.setSeverity(Severity.CRITICAL);
        emergencyRequestRepository.save(reqA);

        assertTrue(priorityManager.reorder(reqA));

        // reqA (CRITICAL) must now be at the head
        assertEquals(reqA.getRequestId(), priorityManager.peek().orElseThrow().getRequestId());

        // Now test immediate danger update: reqB gets immediateDanger=true, reqA demoted to HIGH
        reqA.setSeverity(Severity.HIGH);
        reqA.setImmediateDanger(false);
        reqB.setImmediateDanger(true);
        emergencyRequestRepository.save(reqA);
        emergencyRequestRepository.save(reqB);

        assertTrue(priorityManager.reorder(reqA));
        assertTrue(priorityManager.reorder(reqB));

        // Both are HIGH, but reqB has immediateDanger=true -> reqB must be at head
        assertEquals(reqB.getRequestId(), priorityManager.peek().orElseThrow().getRequestId());
    }

    @Test
    @DisplayName("Removal: remove(requestId) extracts request from queue without altering database state")
    void testRemovalFromQueue() {
        FoodRequest req = createPersistedRequest(Severity.HIGH, RequestStatus.QUEUED, false, false);
        assertTrue(priorityManager.enqueue(req));
        assertEquals(1, priorityManager.getQueueSize());

        // Remove from in-memory queue
        assertTrue(priorityManager.remove(req.getRequestId()));
        assertEquals(0, priorityManager.getQueueSize());

        // Removing non-existent ID returns false
        assertFalse(priorityManager.remove(99999L));

        // In-memory removal must NOT modify or delete the database entity
        EmergencyRequest dbRequest = emergencyRequestRepository.findById(req.getRequestId()).orElse(null);
        assertNotNull(dbRequest, "Database record must remain intact when removed from in-memory queue");
        assertEquals(RequestStatus.QUEUED, dbRequest.getStatus(), "Database status must not change implicitly");
    }

    @Test
    @DisplayName("Repository synchronization: rebuilds in-memory queue from persisted QUEUED records")
    void testSyncWithRepository() {
        priorityManager.clear();
        assertEquals(0, priorityManager.getQueueSize());

        FoodRequest q1 = createPersistedRequest(Severity.LOW, RequestStatus.QUEUED, false, false);
        FoodRequest q2 = createPersistedRequest(Severity.CRITICAL, RequestStatus.QUEUED, true, false);
        FoodRequest nonQueued = createPersistedRequest(Severity.HIGH, RequestStatus.ASSIGNED, false, false);

        priorityManager.syncWithRepository();

        // Only q1 and q2 (status QUEUED) should be in the queue
        assertTrue(priorityManager.getQueueSize() >= 2);

        List<EmergencyRequest> queued = priorityManager.getQueuedRequests();
        assertTrue(queued.stream().anyMatch(r -> r.getRequestId().equals(q1.getRequestId())));
        assertTrue(queued.stream().anyMatch(r -> r.getRequestId().equals(q2.getRequestId())));
        assertFalse(queued.stream().anyMatch(r -> r.getRequestId().equals(nonQueued.getRequestId())));
    }

    @Test
    @DisplayName("getQueuedRequests returns an unmodifiable snapshot in exact priority order")
    void testSnapshotImmutabilityAndOrder() {
        FoodRequest low = createPersistedRequest(Severity.LOW, RequestStatus.QUEUED, false, false);
        FoodRequest med = createPersistedRequest(Severity.MEDIUM, RequestStatus.QUEUED, false, false);
        FoodRequest high = createPersistedRequest(Severity.HIGH, RequestStatus.QUEUED, false, false);

        priorityManager.enqueue(low);
        priorityManager.enqueue(med);
        priorityManager.enqueue(high);

        List<EmergencyRequest> snapshot = priorityManager.getQueuedRequests();
        assertEquals(3, snapshot.size());
        assertEquals(high.getRequestId(), snapshot.get(0).getRequestId());
        assertEquals(med.getRequestId(), snapshot.get(1).getRequestId());
        assertEquals(low.getRequestId(), snapshot.get(2).getRequestId());

        // Assert unmodifiable list
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add(low));
    }

    @Test
    @DisplayName("Review visibility: unassessed and review-required requests are queryable without entering the queue")
    void testReviewVisibility() {
        // Persist unassessed request
        FoodRequest unassessed = createPersistedRequest(null, RequestStatus.NEW, false, false);
        // Persist review-required request
        FoodRequest reviewRequired = createPersistedRequest(Severity.HIGH, RequestStatus.NEW, false, true);
        // Persist standard queued request
        FoodRequest queued = createPersistedRequest(Severity.HIGH, RequestStatus.QUEUED, false, false);
        priorityManager.enqueue(queued);

        List<EmergencyRequest> reviewList = priorityManager.getPendingReviewRequests();
        assertNotNull(reviewList);
        assertTrue(reviewList.stream().anyMatch(r -> r.getRequestId().equals(unassessed.getRequestId())));
        assertTrue(reviewList.stream().anyMatch(r -> r.getRequestId().equals(reviewRequired.getRequestId())));

        // Verify unassessed items did NOT enter operational queue
        List<EmergencyRequest> queuedList = priorityManager.getQueuedRequests();
        assertEquals(1, queuedList.size());
        assertEquals(queued.getRequestId(), queuedList.getFirst().getRequestId());
    }

    @Test
    @DisplayName("Sustenance tie-breaker in queue: 48-hour food request ranks above 0-hour request even with more packets and earlier report time")
    void testFoodHoursSinceLastMealPriorityInQueue() {
        // req0h: 500 packets, 0 hours since last meal, reported earlier
        FoodRequest req0h = new FoodRequest();
        req0h.setZone(testZone);
        req0h.setPeopleAffected(2);
        req0h.setDescription("0-hour food request");
        req0h.setSeverity(Severity.HIGH);
        req0h.setStatus(RequestStatus.QUEUED);
        req0h.setImmediateDanger(false);
        req0h.setReviewRequired(false);
        req0h.setFoodPacketsRequired(500);
        req0h.setHoursSinceLastMeal(0);
        req0h.setCreatedAt(LocalDateTime.of(2026, 10, 25, 8, 0, 0));
        req0h = emergencyRequestRepository.save(req0h);

        // req48h: 5 packets, 48 hours since last meal, reported later
        FoodRequest req48h = new FoodRequest();
        req48h.setZone(testZone);
        req48h.setPeopleAffected(2);
        req48h.setDescription("48-hour food request");
        req48h.setSeverity(Severity.HIGH);
        req48h.setStatus(RequestStatus.QUEUED);
        req48h.setImmediateDanger(false);
        req48h.setReviewRequired(false);
        req48h.setFoodPacketsRequired(5);
        req48h.setHoursSinceLastMeal(48);
        req48h.setCreatedAt(LocalDateTime.of(2026, 10, 25, 11, 0, 0));
        req48h = emergencyRequestRepository.save(req48h);

        // Enqueue both (even enqueuing req0h first)
        assertTrue(priorityManager.enqueue(req0h));
        assertTrue(priorityManager.enqueue(req48h));

        // 48-hour request must be at the head of the priority queue
        assertEquals(req48h.getRequestId(), priorityManager.peek().orElseThrow().getRequestId(),
                "48-hour food request must be at head of queue above 0-hour food request");

        // Polling order: 48-hour first, then 0-hour
        assertEquals(req48h.getRequestId(), priorityManager.poll().orElseThrow().getRequestId());
        assertEquals(req0h.getRequestId(), priorityManager.poll().orElseThrow().getRequestId());
    }

    @Test
    @DisplayName("Queue is re-sorted when severity changes dynamically")
    void testQueueResortedWhenSeverityChanges() {
        FoodRequest req48h = new FoodRequest();
        req48h.setZone(testZone);
        req48h.setPeopleAffected(2);
        req48h.setDescription("48h medium");
        req48h.setSeverity(Severity.MEDIUM);
        req48h.setStatus(RequestStatus.QUEUED);
        req48h.setImmediateDanger(false);
        req48h.setReviewRequired(false);
        req48h.setFoodPacketsRequired(10);
        req48h.setHoursSinceLastMeal(48);
        req48h.setCreatedAt(LocalDateTime.of(2026, 10, 25, 10, 0, 0));
        req48h = emergencyRequestRepository.save(req48h);

        FoodRequest req0h = new FoodRequest();
        req0h.setZone(testZone);
        req0h.setPeopleAffected(2);
        req0h.setDescription("0h medium");
        req0h.setSeverity(Severity.MEDIUM);
        req0h.setStatus(RequestStatus.QUEUED);
        req0h.setImmediateDanger(false);
        req0h.setReviewRequired(false);
        req0h.setFoodPacketsRequired(10);
        req0h.setHoursSinceLastMeal(0);
        req0h.setCreatedAt(LocalDateTime.of(2026, 10, 25, 9, 0, 0));
        req0h = emergencyRequestRepository.save(req0h);

        assertTrue(priorityManager.enqueue(req0h));
        assertTrue(priorityManager.enqueue(req48h));

        // Initially both MEDIUM: req48h at head due to 48 hours > 0 hours
        assertEquals(req48h.getRequestId(), priorityManager.peek().orElseThrow().getRequestId());

        // Elevate req0h to CRITICAL -> re-sort
        req0h.setSeverity(Severity.CRITICAL);
        emergencyRequestRepository.save(req0h);
        assertTrue(priorityManager.reorder(req0h));

        // req0h (CRITICAL) must now be at head over req48h (MEDIUM)
        assertEquals(req0h.getRequestId(), priorityManager.peek().orElseThrow().getRequestId());

        // Now elevate req48h to CRITICAL -> re-sort
        req48h.setSeverity(Severity.CRITICAL);
        emergencyRequestRepository.save(req48h);
        assertTrue(priorityManager.reorder(req48h));

        // Both are now CRITICAL: req48h must return to the head because 48 hours > 0 hours
        assertEquals(req48h.getRequestId(), priorityManager.peek().orElseThrow().getRequestId());
    }
}

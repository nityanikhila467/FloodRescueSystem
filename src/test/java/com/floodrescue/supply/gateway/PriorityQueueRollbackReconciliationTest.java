package com.floodrescue.supply.gateway;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.priority.PriorityManager;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.repository.ZoneRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration Test Suite for Priority Queue Rollback Consistency:
 * Verifies that Spring TransactionSynchronizationManager properly reconciles
 * Person 1's in-memory PriorityManager queue with the database repository
 * whenever a database transaction containing status transitions rolls back.
 */
@SpringBootTest
@DisplayName("Person 3: Priority Queue Rollback Reconciliation Tests")
class PriorityQueueRollbackReconciliationTest {

    @Autowired
    private SupplyRequestGateway supplyRequestGateway;

    @Autowired
    private PriorityManager priorityManager;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private HistoryRepository historyRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Zone zoneA;

    @BeforeEach
    void setUp() {
        zoneA = zoneRepository.findByZoneName("Zone A")
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 12500, 2.8)));
        cleanup();
        priorityManager.syncWithRepository();
    }

    @AfterEach
    void tearDown() {
        cleanup();
        priorityManager.syncWithRepository();
    }

    private void cleanup() {
        emergencyRequestRepository.findAll().stream()
                .filter(r -> "TEST_ROLLBACK".equals(r.getCorrelationId()))
                .forEach(r -> {
                    historyRepository.findByRequestIdOrderByEventTimestampAsc(r.getRequestId())
                            .forEach(historyRepository::delete);
                    priorityManager.remove(r.getRequestId());
                    emergencyRequestRepository.delete(r);
                });
    }

    private FoodRequest createRequest(RequestStatus status, Severity severity, boolean immediateDanger) {
        FoodRequest req = new FoodRequest(50, 4, "Rations");
        req.setZone(zoneA);
        req.setStatus(status);
        req.setSeverity(severity);
        req.setImmediateDanger(immediateDanger);
        req.setCorrelationId("TEST_ROLLBACK");
        FoodRequest saved = emergencyRequestRepository.save(req);
        if (status == RequestStatus.QUEUED && severity != null && !saved.isReviewRequired()) {
            priorityManager.enqueue(saved);
        }
        return saved;
    }

    private boolean isQueuedInPriorityManager(Long reqId) {
        return priorityManager.getQueuedRequests().stream()
                .anyMatch(r -> r.getRequestId().equals(reqId));
    }

    @Test
    @DisplayName("Test 1: QUEUED -> IN_PROGRESS followed by transaction rollback restores request to queue")
    void testRollback_QueuedToInProgress_RestoresRequestToQueue() {
        FoodRequest req = createRequest(RequestStatus.QUEUED, Severity.HIGH, false);
        assertTrue(isQueuedInPriorityManager(req.getRequestId()), "Precondition: Request must be in PriorityManager");

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.execute(status -> {
            boolean transitioned = supplyRequestGateway.transitionRequestStatus(
                    req.getRequestId(), RequestStatus.IN_PROGRESS, "OFFICER", "Field start");
            assertTrue(transitioned);

            // Inside active transaction: request is removed from in-memory queue
            assertFalse(isQueuedInPriorityManager(req.getRequestId()),
                    "Inside transaction: Request should be removed from in-memory queue");

            // Trigger transaction rollback
            status.setRollbackOnly();
            return null;
        });

        // After transaction rollback:
        // 1. Database status must revert to QUEUED
        EmergencyRequest dbReq = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.QUEUED, dbReq.getStatus(), "Database status must roll back to QUEUED");

        // 2. In-memory PriorityManager must be reconciled and restore the request!
        assertTrue(isQueuedInPriorityManager(req.getRequestId()),
                "Post-rollback: In-memory PriorityManager must be restored with QUEUED request");
    }

    @Test
    @DisplayName("Test 2: IN_PROGRESS -> QUEUED followed by transaction rollback removes request from queue")
    void testRollback_InProgressToQueued_RemovesRequestFromQueue() {
        FoodRequest req = createRequest(RequestStatus.IN_PROGRESS, Severity.HIGH, false);
        assertFalse(isQueuedInPriorityManager(req.getRequestId()), "Precondition: Request must NOT be in PriorityManager");

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.execute(status -> {
            boolean transitioned = supplyRequestGateway.transitionRequestStatus(
                    req.getRequestId(), RequestStatus.QUEUED, "OFFICER", "Re-queuing");
            assertTrue(transitioned);

            // Inside active transaction: request entered in-memory queue
            assertTrue(isQueuedInPriorityManager(req.getRequestId()),
                    "Inside transaction: Request should be in in-memory queue");

            // Trigger transaction rollback
            status.setRollbackOnly();
            return null;
        });

        // After transaction rollback:
        // 1. Database status must revert to IN_PROGRESS
        EmergencyRequest dbReq = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.IN_PROGRESS, dbReq.getStatus(), "Database status must roll back to IN_PROGRESS");

        // 2. In-memory PriorityManager must be reconciled and remove the request!
        assertFalse(isQueuedInPriorityManager(req.getRequestId()),
                "Post-rollback: In-memory PriorityManager must remove the request because DB committed status is IN_PROGRESS");
    }

    @Test
    @DisplayName("Test 3: Successful transaction commit does not trigger unnecessary rollback reconciliation")
    void testCommit_QueuedToInProgress_DoesNotTriggerRollbackReconciliation() {
        FoodRequest req = createRequest(RequestStatus.QUEUED, Severity.HIGH, false);
        assertTrue(isQueuedInPriorityManager(req.getRequestId()));

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.execute(status -> {
            boolean transitioned = supplyRequestGateway.transitionRequestStatus(
                    req.getRequestId(), RequestStatus.IN_PROGRESS, "OFFICER", "Field start");
            assertTrue(transitioned);
            return null; // Commit normally
        });

        // After successful commit:
        // Database status is IN_PROGRESS
        EmergencyRequest dbReq = emergencyRequestRepository.findById(req.getRequestId()).orElseThrow();
        assertEquals(RequestStatus.IN_PROGRESS, dbReq.getStatus());

        // In-memory queue remains without the request
        assertFalse(isQueuedInPriorityManager(req.getRequestId()),
                "Post-commit: Request should remain removed from in-memory queue");
    }

    @Test
    @DisplayName("Test 4: Multiple request transitions in one transaction are reconciled correctly after rollback")
    void testRollback_MultipleTransitionsInOneTransaction_ReconciledCorrectly() {
        FoodRequest req1 = createRequest(RequestStatus.QUEUED, Severity.HIGH, false);
        FoodRequest req2 = createRequest(RequestStatus.IN_PROGRESS, Severity.CRITICAL, false);
        FoodRequest req3 = createRequest(RequestStatus.QUEUED, Severity.MEDIUM, false);

        assertTrue(isQueuedInPriorityManager(req1.getRequestId()));
        assertFalse(isQueuedInPriorityManager(req2.getRequestId()));
        assertTrue(isQueuedInPriorityManager(req3.getRequestId()));

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.execute(status -> {
            supplyRequestGateway.transitionRequestStatus(req1.getRequestId(), RequestStatus.IN_PROGRESS, "OP", "Start 1");
            supplyRequestGateway.transitionRequestStatus(req2.getRequestId(), RequestStatus.QUEUED, "OP", "Queue 2");
            supplyRequestGateway.transitionRequestStatus(req3.getRequestId(), RequestStatus.IN_PROGRESS, "OP", "Start 3");

            // Inside transaction: 1 & 3 removed, 2 added
            assertFalse(isQueuedInPriorityManager(req1.getRequestId()));
            assertTrue(isQueuedInPriorityManager(req2.getRequestId()));
            assertFalse(isQueuedInPriorityManager(req3.getRequestId()));

            // Abort transaction
            status.setRollbackOnly();
            return null;
        });

        // Post-rollback reconciliation must restore original state for all 3 requests:
        assertTrue(isQueuedInPriorityManager(req1.getRequestId()), "Req 1 must be restored to queue");
        assertFalse(isQueuedInPriorityManager(req2.getRequestId()), "Req 2 must be evicted from queue");
        assertTrue(isQueuedInPriorityManager(req3.getRequestId()), "Req 3 must be restored to queue");

        assertEquals(RequestStatus.QUEUED, emergencyRequestRepository.findById(req1.getRequestId()).orElseThrow().getStatus());
        assertEquals(RequestStatus.IN_PROGRESS, emergencyRequestRepository.findById(req2.getRequestId()).orElseThrow().getStatus());
        assertEquals(RequestStatus.QUEUED, emergencyRequestRepository.findById(req3.getRequestId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("Test 5: Reconciliation does not introduce duplicate queue entries")
    void testRollback_ReconciliationDoesNotIntroduceDuplicateQueueEntries() {
        FoodRequest req1 = createRequest(RequestStatus.QUEUED, Severity.HIGH, false);
        FoodRequest req2 = createRequest(RequestStatus.QUEUED, Severity.CRITICAL, false);

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.execute(status -> {
            supplyRequestGateway.transitionRequestStatus(req1.getRequestId(), RequestStatus.IN_PROGRESS, "OP", "1");
            supplyRequestGateway.transitionRequestStatus(req2.getRequestId(), RequestStatus.IN_PROGRESS, "OP", "2");

            status.setRollbackOnly();
            return null;
        });

        // Verify queue integrity after rollback
        List<EmergencyRequest> queuedSnapshot = priorityManager.getQueuedRequests();
        Set<Long> uniqueIds = queuedSnapshot.stream().map(EmergencyRequest::getRequestId).collect(Collectors.toSet());

        assertEquals(uniqueIds.size(), queuedSnapshot.size(), "Queue must contain zero duplicate request IDs");
        assertEquals(priorityManager.getQueueSize(), queuedSnapshot.size(), "Queue size must match unique snapshot count");
    }

    @Test
    @DisplayName("Test 6: Existing deterministic priority ordering is preserved after rollback reconciliation")
    void testRollback_PreservesDeterministicPriorityOrdering() {
        FoodRequest reqLow = createRequest(RequestStatus.QUEUED, Severity.LOW, false);
        FoodRequest reqMed = createRequest(RequestStatus.QUEUED, Severity.MEDIUM, false);
        FoodRequest reqCrit = createRequest(RequestStatus.QUEUED, Severity.CRITICAL, true); // Highest priority

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.execute(status -> {
            supplyRequestGateway.transitionRequestStatus(reqCrit.getRequestId(), RequestStatus.IN_PROGRESS, "OP", "Crit");
            supplyRequestGateway.transitionRequestStatus(reqMed.getRequestId(), RequestStatus.IN_PROGRESS, "OP", "Med");

            status.setRollbackOnly();
            return null;
        });

        // After rollback, all 3 are in the queue.
        // Priority ordering must place CRITICAL before MEDIUM, and MEDIUM before LOW.
        List<EmergencyRequest> ordered = priorityManager.getQueuedRequests();

        int critIndex = -1;
        int medIndex = -1;
        int lowIndex = -1;

        for (int i = 0; i < ordered.size(); i++) {
            Long id = ordered.get(i).getRequestId();
            if (id.equals(reqCrit.getRequestId())) critIndex = i;
            if (id.equals(reqMed.getRequestId())) medIndex = i;
            if (id.equals(reqLow.getRequestId())) lowIndex = i;
        }

        assertTrue(critIndex >= 0 && medIndex >= 0 && lowIndex >= 0, "All 3 requests must be present in queue");
        assertTrue(critIndex < medIndex, "CRITICAL priority request must precede MEDIUM priority request");
        assertTrue(medIndex < lowIndex, "MEDIUM priority request must precede LOW priority request");
    }
}


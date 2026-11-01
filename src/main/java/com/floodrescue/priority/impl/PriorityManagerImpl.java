package com.floodrescue.priority.impl;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.priority.PriorityManager;
import com.floodrescue.priority.RequestPriorityComparator;
import com.floodrescue.repository.EmergencyRequestRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;

/**
 * Service implementation of PriorityManager using Java's PriorityQueue.
 * Enforces deterministic request ordering, thread-safe queue mutations,
 * duplicate prevention by request ID, and explicit heap reheapification.
 *
 * Reference: Person 1 Master Prompt Section 7 & SRS F8-F12, F15
 */
@Service
public class PriorityManagerImpl implements PriorityManager {

    private final EmergencyRequestRepository emergencyRequestRepository;

    // In-memory binary heap ordered deterministically by RequestPriorityComparator
    private final PriorityQueue<EmergencyRequest> priorityQueue;

    // Fast lookup index mapping requestId -> EmergencyRequest to prevent duplicates and enable O(1) existence checks
    private final Map<Long, EmergencyRequest> queuedMap;

    public PriorityManagerImpl(EmergencyRequestRepository emergencyRequestRepository) {
        this.emergencyRequestRepository = emergencyRequestRepository;
        this.priorityQueue = new PriorityQueue<>(new RequestPriorityComparator());
        this.queuedMap = new HashMap<>();
    }

    /**
     * Reconstructs the in-memory priority queue from persisted QUEUED requests on startup.
     */
    @PostConstruct
    public synchronized void init() {
        syncWithRepository();
    }

    @Override
    public synchronized boolean enqueue(EmergencyRequest request) {
        if (!isEligible(request)) {
            return false;
        }

        // Prevent duplicate entries for the same request ID
        if (queuedMap.containsKey(request.getRequestId())) {
            return false;
        }

        queuedMap.put(request.getRequestId(), request);
        priorityQueue.add(request);
        return true;
    }

    @Override
    @Transactional
    public synchronized boolean transitionToQueuedAndEnqueue(EmergencyRequest request) {
        if (request == null || request.getRequestId() == null) {
            return false;
        }
        // Strict lifecycle check: request must currently be in ASSESSED status with valid severity
        if (request.getStatus() != RequestStatus.ASSESSED || request.getSeverity() == null || request.isReviewRequired()) {
            return false;
        }

        // Transition status explicitly and persist
        request.setStatus(RequestStatus.QUEUED);
        EmergencyRequest saved = emergencyRequestRepository.save(request);

        boolean enqueued = enqueue(saved);
        if (!enqueued) {
            throw new IllegalStateException(
                    "Failed to enqueue request in priority queue (possible duplicate ID or queue constraint): " + saved.getRequestId());
        }
        return true;
    }

    @Override
    public synchronized Optional<EmergencyRequest> peek() {
        if (queuedMap.isEmpty()) {
            return Optional.empty();
        }
        resortIfStale();
        return Optional.ofNullable(priorityQueue.peek());
    }

    @Override
    public synchronized Optional<EmergencyRequest> poll() {
        if (queuedMap.isEmpty()) {
            return Optional.empty();
        }
        resortIfStale();
        EmergencyRequest polled = priorityQueue.poll();
        if (polled != null) {
            queuedMap.remove(polled.getRequestId());
        }
        return Optional.ofNullable(polled);
    }

    @Override
    public synchronized boolean remove(Long requestId) {
        if (requestId == null) {
            return false;
        }
        EmergencyRequest existing = queuedMap.remove(requestId);
        if (existing != null) {
            priorityQueue.remove(existing);
            return true;
        }
        return false;
    }

    @Override
    public synchronized boolean reorder(EmergencyRequest request) {
        if (request == null || request.getRequestId() == null) {
            return false;
        }

        Long id = request.getRequestId();
        if (!queuedMap.containsKey(id)) {
            // Not currently in queue; attempt enqueue if eligible
            return isEligible(request) && enqueue(request);
        }

        // Remove old entry to clear prior heap position
        EmergencyRequest old = queuedMap.remove(id);
        priorityQueue.remove(old);

        // If updated request is still eligible, re-insert to reheapify cleanly
        if (isEligible(request)) {
            queuedMap.put(id, request);
            priorityQueue.add(request);
            resortIfStale();
            return true;
        }

        // Request became ineligible (e.g., status changed or review flagged); remains removed
        return false;
    }

    @Override
    public synchronized void rebuild(Collection<EmergencyRequest> requests) {
        clear();
        if (requests == null) {
            return;
        }
        for (EmergencyRequest req : requests) {
            if (isEligible(req) && !queuedMap.containsKey(req.getRequestId())) {
                queuedMap.put(req.getRequestId(), req);
                priorityQueue.add(req);
            }
        }
    }

    @Override
    public synchronized void syncWithRepository() {
        List<EmergencyRequest> persistedQueued = emergencyRequestRepository.findByStatus(RequestStatus.QUEUED);
        rebuild(persistedQueued);
    }

    @Override
    public synchronized List<EmergencyRequest> getQueuedRequests() {
        List<EmergencyRequest> snapshot = new ArrayList<>(queuedMap.values());
        snapshot.sort(new RequestPriorityComparator());
        return Collections.unmodifiableList(snapshot);
    }

    private void resortIfStale() {
        List<EmergencyRequest> current = new ArrayList<>(queuedMap.values());
        priorityQueue.clear();
        priorityQueue.addAll(current);
    }

    @Override
    public synchronized int getQueueSize() {
        return priorityQueue.size();
    }

    @Override
    public boolean isEligible(EmergencyRequest request) {
        if (request == null) {
            return false;
        }
        if (request.getRequestId() == null) {
            return false;
        }
        if (request.getSeverity() == null) {
            return false; // Null severity requests must never enter operational dispatch queue
        }
        if (request.getStatus() != RequestStatus.QUEUED) {
            return false; // Only explicitly QUEUED requests may reside in priority queue
        }
        if (request.isReviewRequired()) {
            return false; // Flagged requests must be reviewed before entering dispatch queue
        }
        return true;
    }

    @Override
    public List<EmergencyRequest> getPendingReviewRequests() {
        // Collect requests that are unassessed, flagged for operator review, or awaiting officer confirmation
        LinkedHashSet<EmergencyRequest> reviewSet = new LinkedHashSet<>();
        reviewSet.addAll(emergencyRequestRepository.findByStatus(RequestStatus.NEW));
        reviewSet.addAll(emergencyRequestRepository.findBySeverityIsNull());
        reviewSet.addAll(emergencyRequestRepository.findByReviewRequiredTrue());
        reviewSet.addAll(emergencyRequestRepository.findByOfficerReviewedFalse());

        List<EmergencyRequest> filtered = reviewSet.stream()
                .filter(r -> r.getStatus() != RequestStatus.RESOLVED && r.getStatus() != RequestStatus.REJECTED)
                .toList();

        return Collections.unmodifiableList(filtered);
    }

    @Override
    public synchronized void clear() {
        priorityQueue.clear();
        queuedMap.clear();
    }
}

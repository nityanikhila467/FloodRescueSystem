package com.floodrescue.priority;

import com.floodrescue.model.EmergencyRequest;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Service interface for Deterministic Priority Queue management.
 * Governs in-memory priority ordering for eligible emergency requests (Person 1 - SRS F8-F12, F15).
 *
 * Operational Separation Notice:
 * The priority queue represents an in-memory dispatch candidate structure.
 * Calling poll() or remove() removes a request strictly from the in-memory queue;
 * it does NOT alter the request's persisted status or imply that the request was assigned,
 * resolved, or otherwise completed. Lifecycle transitions must be executed separately
 * by the responsible operational workflow.
 */
public interface PriorityManager {

    /**
     * Enqueues an eligible emergency request into the priority queue.
     * Rejects ineligible requests (null, null severity, status != QUEUED, reviewRequired == true)
     * and prevents duplicate entries for the same request ID.
     *
     * @param request the emergency request to enqueue
     * @return true if successfully enqueued, false if rejected or already present
     */
    boolean enqueue(EmergencyRequest request);

    /**
     * Explicitly transitions a persisted ASSESSED request to QUEUED status,
     * persists the status change to the repository, and enqueues it.
     *
     * @param request the assessed emergency request to transition and enqueue
     * @return true if successfully transitioned and enqueued, false if ineligible
     */
    boolean transitionToQueuedAndEnqueue(EmergencyRequest request);

    /**
     * Retrieves, but does not remove, the highest priority request in the queue.
     *
     * @return an Optional containing the highest priority request, or empty if queue is empty
     */
    Optional<EmergencyRequest> peek();

    /**
     * Retrieves and removes the highest priority request from the in-memory queue.
     * Does NOT update persisted request status or imply handoff/assignment.
     *
     * @return an Optional containing the dequeued request, or empty if queue is empty
     */
    Optional<EmergencyRequest> poll();

    /**
     * Removes a request by its ID from the in-memory priority queue.
     * Used when a request transitions to ASSIGNED, IN_PROGRESS, RESOLVED, REJECTED,
     * or WAITING_FOR_RESOURCES. Does NOT modify persisted database state.
     *
     * @param requestId the ID of the request to remove
     * @return true if the request was present and removed, false otherwise
     */
    boolean remove(Long requestId);

    /**
     * Re-positions a request in the queue after a priority-affecting field has changed
     * (e.g., severity elevation or immediate danger update).
     * Explicitly removes the existing entry and re-inserts it to guarantee heap consistency.
     *
     * @param request the updated emergency request
     * @return true if successfully repositioned, false if not queued or no longer eligible
     */
    boolean reorder(EmergencyRequest request);

    /**
     * Rebuilds the in-memory queue from a provided collection of requests,
     * filtering for eligibility and preventing duplicate IDs.
     *
     * @param requests collection of requests to populate the queue
     */
    void rebuild(Collection<EmergencyRequest> requests);

    /**
     * Re-synchronizes the in-memory queue from the database by querying all requests
     * with status QUEUED and non-null severity.
     */
    void syncWithRepository();

    /**
     * Returns an unmodifiable snapshot list of all currently queued requests,
     * sorted in exact deterministic priority order from highest to lowest.
     *
     * @return unmodifiable list of queued requests
     */
    List<EmergencyRequest> getQueuedRequests();

    /**
     * Returns the current number of requests waiting in the priority queue.
     *
     * @return queue size
     */
    int getQueueSize();

    /**
     * Evaluates whether a request meets strict operational queue eligibility criteria:
     * - Must not be null
     * - Must have a non-null persisted requestId
     * - Must have an assigned severity (not null)
     * - Must have status QUEUED
     * - Must have reviewRequired == false
     *
     * @param request the emergency request to inspect
     * @return true if eligible for the priority queue, false otherwise
     */
    boolean isEligible(EmergencyRequest request);

    /**
     * Retrieves all persisted requests that are unassessed (status NEW or null severity)
     * or flagged reviewRequired == true, for operator review.
     *
     * @return list of requests requiring review or assessment
     */
    List<EmergencyRequest> getPendingReviewRequests();

    /**
     * Clears all entries from the in-memory priority queue and internal index.
     */
    void clear();
}

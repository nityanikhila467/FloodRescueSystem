package com.floodrescue.rescue.gateway;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.enums.RequestStatus;

import java.util.List;
import java.util.Optional;

/**
 * Technology-neutral gateway interface communicating with Person 1's Emergency Reporting module.
 * Respects system boundaries: reads requests, delegates status transitions, and posts verified outcomes.
 */
public interface RequestGateway {

    /**
     * Retrieves an EmergencyRequest by ID.
     */
    Optional<EmergencyRequest> getRequestById(Long requestId);

    /**
     * Lists active requests of type RESCUE or EVACUATION waiting in QUEUED status.
     */
    List<EmergencyRequest> getQueuedTacticalRequests();

    /**
     * Lists all tactical requests (RESCUE or EVACUATION) across all statuses for operational situational awareness.
     */
    List<EmergencyRequest> getAllTacticalRequests();

    /**
     * Safely transitions an EmergencyRequest's status through Person 1's lifecycle service.
     * Records an audit history event and updates in-memory priority queue tracking accordingly.
     *
     * @param requestId ID of the request to transition
     * @param newStatus targeted RequestStatus
     * @param actor     authorized operator or system actor
     * @param reason    detailed reason for status update
     * @return true if transition was accepted and persisted
     */
    boolean transitionRequestStatus(Long requestId, RequestStatus newStatus, String actor, String reason);

    /**
     * Reports an evacuation milestone or outcome upstream.
     * If people remain, records partial progress without marking the request RESOLVED.
     */
    void reportEvacuationOutcome(Long requestId, int peopleDelivered, int peopleRemaining, String details);
}


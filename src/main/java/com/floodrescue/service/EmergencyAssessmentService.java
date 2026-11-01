package com.floodrescue.service;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.enums.Severity;

import java.util.List;

/**
 * Service for assessing emergency request severity and managing downstream priority queue admission.
 * Reference: SRS Section 3.1 (F8, F13, F15), Person 1 Master Prompt Section 5 & 6
 */
public interface EmergencyAssessmentService {

    /**
     * Assesses the severity of a single persisted emergency request using the configured ML predictor.
     * On success: records predicted severity, logs ASSESSMENT event, and enqueues into PriorityManager.
     * On failure: sets reviewRequired=true, leaves severity null, logs ASSESSMENT_FAILED, and keeps out of queue.
     *
     * @param requestId the ID of the emergency request to assess
     * @return the updated emergency request
     */
    EmergencyRequest assessRequest(Long requestId);

    /**
     * Batch-assesses all emergency requests associated with a single report submission (correlation ID).
     *
     * @param correlationId the correlation ID shared by requests from the submission
     * @return list of assessed emergency requests
     */
    List<EmergencyRequest> assessRequestsByCorrelationId(String correlationId);

    /**
     * Allows an authorized human officer to override the predicted severity with an operational reason.
     * Records the override in request history, saves the audit details, and reorders the priority queue.
     *
     * @param requestId the ID of the emergency request to override
     * @param newSeverity the human-assigned severity level
     * @param reason operational rationale for the override (required, cannot be blank)
     * @param officerName identifier of the reviewing officer
     * @return the updated emergency request
     */
    EmergencyRequest overrideSeverity(Long requestId, Severity newSeverity, String reason, String officerName);

    /**
     * Allows an authorized human officer to accept and confirm the ML-predicted severity.
     * Records the acceptance in request history and ensures priority queue synchronization.
     *
     * @param requestId the ID of the emergency request to accept
     * @param officerName identifier of the reviewing officer
     * @return the updated emergency request
     */
    EmergencyRequest acceptSeverity(Long requestId, String officerName);
}

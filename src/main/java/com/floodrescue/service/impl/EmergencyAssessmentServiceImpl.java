package com.floodrescue.service.impl;

import com.floodrescue.ml.SeverityPredictionResult;
import com.floodrescue.ml.SeverityPredictor;
import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.priority.PriorityManager;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.service.EmergencyAssessmentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementation of EmergencyAssessmentService.
 * Coordinates severity estimation via SeverityPredictor, persists audit events,
 * and hands off eligible requests to PriorityManager.
 *
 * Enforces Zero Severity Fabrication:
 * If ML prediction fails or times out, severity strictly remains null and the request
 * is flagged with reviewRequired=true, keeping it out of the operational dispatch queue.
 *
 * Reference: SRS Section 3.1 (F8, F13, F15), Person 1 Master Prompt Section 5, 6, 7
 */
@Service
public class EmergencyAssessmentServiceImpl implements EmergencyAssessmentService {

    private static final Logger log = LoggerFactory.getLogger(EmergencyAssessmentServiceImpl.class);

    private final EmergencyRequestRepository emergencyRequestRepository;
    private final HistoryRepository historyRepository;
    private final SeverityPredictor severityPredictor;
    private final PriorityManager priorityManager;

    public EmergencyAssessmentServiceImpl(
            EmergencyRequestRepository emergencyRequestRepository,
            HistoryRepository historyRepository,
            SeverityPredictor severityPredictor,
            PriorityManager priorityManager) {
        this.emergencyRequestRepository = emergencyRequestRepository;
        this.historyRepository = historyRepository;
        this.severityPredictor = severityPredictor;
        this.priorityManager = priorityManager;
    }

    @Override
    @Transactional
    public EmergencyRequest assessRequest(Long requestId) {
        if (requestId == null) {
            throw new IllegalArgumentException("Request ID cannot be null");
        }

        EmergencyRequest request = emergencyRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Emergency request not found with ID: " + requestId));

        // Safeguard against duplicate assessment of already assessed and queued requests
        if (request.getStatus() == RequestStatus.QUEUED && request.getSeverity() != null) {
            log.info("Request #{} is already assessed with severity {} and queued. Skipping repeat assessment.",
                    requestId, request.getSeverity());
            return request;
        }

        // Safeguard against assessing requests in active/terminal lifecycle states
        if (request.getStatus() != RequestStatus.NEW && request.getStatus() != RequestStatus.ASSESSED) {
            throw new IllegalStateException("Cannot assess request in lifecycle status: " + request.getStatus());
        }

        String initialStatusName = request.getStatus().name();

        // 1. Invoke ML predictor
        SeverityPredictionResult result = severityPredictor.predictSeverity(request);

        if (result.isSuccess()) {
            // Assessment Succeeded
            request.setSeverity(result.getSeverity());
            request.setStatus(RequestStatus.ASSESSED);
            request.setReviewRequired(false);
            EmergencyRequest saved = emergencyRequestRepository.save(request);

            StringBuilder details = new StringBuilder();
            details.append("Severity predicted as ").append(result.getSeverity());
            if (result.getConfidence() != null) {
                details.append(" (confidence: ").append(result.getConfidence()).append(")");
            }
            if (result.getModelVersion() != null) {
                details.append(" (model: ").append(result.getModelVersion()).append(")");
            }

            RequestEvent assessmentEvent = new RequestEvent(
                    saved.getRequestId(),
                    saved.getCorrelationId(),
                    "ASSESSMENT",
                    initialStatusName,
                    RequestStatus.ASSESSED.name(),
                    "ML_PREDICTOR",
                    details.toString()
            );
            historyRepository.save(assessmentEvent);

            // 2. Transition request to QUEUED and insert into operational PriorityManager
            priorityManager.transitionToQueuedAndEnqueue(saved);

            return saved;
        } else {
            // Assessment Failed (Zero Severity Fabrication Rule)
            request.setSeverity(null);
            request.setReviewRequired(true);
            request.setStatus(RequestStatus.NEW); // Retain initial NEW status awaiting operator review
            EmergencyRequest saved = emergencyRequestRepository.save(request);

            RequestEvent failureEvent = new RequestEvent(
                    saved.getRequestId(),
                    saved.getCorrelationId(),
                    "ASSESSMENT_FAILED",
                    initialStatusName,
                    RequestStatus.NEW.name(),
                    "ML_PREDICTOR",
                    "Severity prediction failed: " + result.getErrorMessage()
            );
            historyRepository.save(failureEvent);

            log.warn("Assessment failed for request #{}. Severity left unassigned and reviewRequired set to true. Reason: {}",
                    requestId, result.getErrorMessage());

            return saved;
        }
    }

    @Override
    @Transactional
    public List<EmergencyRequest> assessRequestsByCorrelationId(String correlationId) {
        if (correlationId == null || correlationId.trim().isEmpty()) {
            throw new IllegalArgumentException("Correlation ID cannot be null or empty");
        }

        List<EmergencyRequest> requests = emergencyRequestRepository.findByCorrelationId(correlationId);
        List<EmergencyRequest> assessedRequests = new ArrayList<>();

        for (EmergencyRequest request : requests) {
            assessedRequests.add(assessRequest(request.getRequestId()));
        }

        return assessedRequests;
    }

    @Override
    @Transactional
    public EmergencyRequest overrideSeverity(Long requestId, Severity newSeverity, String reason, String officerName) {
        if (requestId == null) {
            throw new IllegalArgumentException("Request ID cannot be null");
        }
        if (newSeverity == null) {
            throw new IllegalArgumentException("New severity must be specified (CRITICAL, HIGH, MEDIUM, LOW)");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Override reason is required and cannot be blank");
        }

        EmergencyRequest request = emergencyRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Emergency request not found with ID: " + requestId));

        Severity oldSeverity = request.getSeverity();
        String oldStatus = request.getStatus() != null ? request.getStatus().name() : RequestStatus.NEW.name();
        String actor = (officerName != null && !officerName.trim().isEmpty()) ? officerName.trim() : "OFFICER";
        LocalDateTime now = LocalDateTime.now();

        // Update request fields
        request.setSeverity(newSeverity);
        request.setOverrideReason(reason.trim());
        request.setReviewedBy(actor);
        request.setReviewedAt(now);
        request.setOfficerReviewed(true);
        request.setReviewRequired(false);

        // Transition from NEW / ASSESSED to QUEUED if needed
        if (request.getStatus() == RequestStatus.NEW || request.getStatus() == RequestStatus.ASSESSED) {
            request.setStatus(RequestStatus.QUEUED);
        }

        EmergencyRequest saved = emergencyRequestRepository.save(request);

        // Log audit event in request history
        String details = String.format("Severity overridden from %s to %s. Reason: %s",
                oldSeverity != null ? oldSeverity.name() : "UNASSIGNED",
                newSeverity.name(),
                reason.trim());

        RequestEvent event = new RequestEvent(
                saved.getRequestId(),
                saved.getCorrelationId(),
                "OFFICER_OVERRIDE",
                oldStatus,
                saved.getStatus().name(),
                actor,
                details
        );
        event.setEventTimestamp(now);
        historyRepository.save(event);

        // Reorder Priority Queue
        priorityManager.reorder(saved);

        log.info("Officer {} successfully overridden severity for request #{} to {}. Priority queue reordered.",
                actor, requestId, newSeverity);

        return saved;
    }

    @Override
    @Transactional
    public EmergencyRequest acceptSeverity(Long requestId, String officerName) {
        if (requestId == null) {
            throw new IllegalArgumentException("Request ID cannot be null");
        }

        EmergencyRequest request = emergencyRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Emergency request not found with ID: " + requestId));

        if (request.getSeverity() == null) {
            throw new IllegalStateException("Cannot accept unassigned severity. Request must first be assessed by ML.");
        }

        String actor = (officerName != null && !officerName.trim().isEmpty()) ? officerName.trim() : "OFFICER";
        String oldStatus = request.getStatus() != null ? request.getStatus().name() : RequestStatus.NEW.name();
        LocalDateTime now = LocalDateTime.now();

        request.setOfficerReviewed(true);
        request.setReviewedBy(actor);
        request.setReviewedAt(now);
        request.setReviewRequired(false);

        if (request.getStatus() == RequestStatus.NEW || request.getStatus() == RequestStatus.ASSESSED) {
            request.setStatus(RequestStatus.QUEUED);
        }

        EmergencyRequest saved = emergencyRequestRepository.save(request);

        RequestEvent event = new RequestEvent(
                saved.getRequestId(),
                saved.getCorrelationId(),
                "SEVERITY_ACCEPTED",
                oldStatus,
                saved.getStatus().name(),
                actor,
                "Officer accepted ML severity: " + saved.getSeverity().name()
        );
        event.setEventTimestamp(now);
        historyRepository.save(event);

        priorityManager.reorder(saved);

        log.info("Officer {} accepted ML severity {} for request #{}.", actor, saved.getSeverity(), requestId);

        return saved;
    }
}

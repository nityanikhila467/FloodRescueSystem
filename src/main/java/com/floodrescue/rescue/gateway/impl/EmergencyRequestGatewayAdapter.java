package com.floodrescue.rescue.gateway.impl;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.RequestType;
import com.floodrescue.priority.PriorityManager;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.rescue.gateway.RequestGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Real production adapter connecting the Rescue & Evacuation module to Person 1's Emergency Reporting system.
 * Reads real requests from EmergencyRequestRepository, records transitions via HistoryRepository,
 * and synchronizes dispatch queue state through PriorityManager.
 */
@Component
public class EmergencyRequestGatewayAdapter implements RequestGateway {

    private static final Logger log = LoggerFactory.getLogger(EmergencyRequestGatewayAdapter.class);

    private final EmergencyRequestRepository emergencyRequestRepository;
    private final HistoryRepository historyRepository;
    private final PriorityManager priorityManager;

    public EmergencyRequestGatewayAdapter(EmergencyRequestRepository emergencyRequestRepository,
                                          HistoryRepository historyRepository,
                                          PriorityManager priorityManager) {
        this.emergencyRequestRepository = emergencyRequestRepository;
        this.historyRepository = historyRepository;
        this.priorityManager = priorityManager;
    }

    @Override
    public Optional<EmergencyRequest> getRequestById(Long requestId) {
        if (requestId == null) return Optional.empty();
        return emergencyRequestRepository.findById(requestId);
    }

    @Override
    public List<EmergencyRequest> getQueuedTacticalRequests() {
        return emergencyRequestRepository.findByStatus(RequestStatus.QUEUED).stream()
                .filter(r -> r.getRequestType() == RequestType.RESCUE || r.getRequestType() == RequestType.EVACUATION)
                .toList();
    }

    @Override
    public List<EmergencyRequest> getAllTacticalRequests() {
        return emergencyRequestRepository.findAll().stream()
                .filter(r -> r.getRequestType() == RequestType.RESCUE || r.getRequestType() == RequestType.EVACUATION)
                .toList();
    }

    @Override
    @Transactional
    public synchronized boolean transitionRequestStatus(Long requestId, RequestStatus newStatus, String actor, String reason) {
        if (requestId == null || newStatus == null) {
            return false;
        }

        Optional<EmergencyRequest> opt = emergencyRequestRepository.findById(requestId);
        if (opt.isEmpty()) {
            log.warn("Cannot transition status: Request #{} not found", requestId);
            return false;
        }

        EmergencyRequest request = opt.get();
        RequestStatus oldStatus = request.getStatus();

        if (oldStatus == newStatus) {
            log.info("Request #{} is already in status {}. No transition needed.", requestId, newStatus);
            return true;
        }

        // If leaving QUEUED, remove from the in-memory priority queue
        if (oldStatus == RequestStatus.QUEUED) {
            priorityManager.remove(requestId);
        }

        // Apply new status and persist
        request.setStatus(newStatus);
        EmergencyRequest saved = emergencyRequestRepository.save(request);

        // Record history audit trail event (F13, F14)
        RequestEvent event = new RequestEvent(
                saved.getRequestId(),
                saved.getCorrelationId(),
                "STATUS_CHANGE",
                oldStatus != null ? oldStatus.name() : "NONE",
                newStatus.name(),
                actor != null ? actor : "RESCUE_MODULE",
                reason != null ? reason : "Operational status updated by Rescue & Evacuation planner"
        );
        historyRepository.save(event);

        log.info("Transitioned Request #{} from {} to {} (Actor: {}, Reason: {})",
                requestId, oldStatus, newStatus, actor, reason);

        return true;
    }

    @Override
    @Transactional
    public void reportEvacuationOutcome(Long requestId, int peopleDelivered, int peopleRemaining, String details) {
        if (requestId == null) return;

        Optional<EmergencyRequest> opt = emergencyRequestRepository.findById(requestId);
        if (opt.isEmpty()) return;

        EmergencyRequest req = opt.get();
        String summary = String.format("Delivered to safety: %d, Remaining in zone: %d. %s",
                peopleDelivered, peopleRemaining, details != null ? details : "");

        RequestEvent event = new RequestEvent(
                req.getRequestId(),
                req.getCorrelationId(),
                "EVACUATION_PROGRESS",
                req.getStatus() != null ? req.getStatus().name() : "UNKNOWN",
                req.getStatus() != null ? req.getStatus().name() : "UNKNOWN",
                "RESCUE_MODULE",
                summary
        );
        historyRepository.save(event);

        log.info("Recorded evacuation progress for Request #{}: {}", requestId, summary);
    }
}


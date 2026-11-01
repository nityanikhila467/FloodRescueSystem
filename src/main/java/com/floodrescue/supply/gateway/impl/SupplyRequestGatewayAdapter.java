package com.floodrescue.supply.gateway.impl;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.RequestType;
import com.floodrescue.priority.PriorityManager;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.gateway.SupplyRequestGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Production Gateway Adapter isolating Person 3 from Person 1's Emergency Reporting module.
 * Queries canonical requests, extracts subtype quantities safely, and persists status transitions
 * with full audit trail logging.
 */
@Component
public class SupplyRequestGatewayAdapter implements SupplyRequestGateway {

    private static final Logger log = LoggerFactory.getLogger(SupplyRequestGatewayAdapter.class);

    private final EmergencyRequestRepository emergencyRequestRepository;
    private final HistoryRepository historyRepository;
    private final PriorityManager priorityManager;

    public SupplyRequestGatewayAdapter(EmergencyRequestRepository emergencyRequestRepository,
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
    public List<FoodRequest> getEligibleFoodRequests() {
        return emergencyRequestRepository.findByRequestType(RequestType.FOOD).stream()
                .filter(this::isEligibleSupplyRequest)
                .filter(FoodRequest.class::isInstance)
                .map(FoodRequest.class::cast)
                .toList();
    }

    @Override
    public List<WaterRequest> getEligibleWaterRequests() {
        return emergencyRequestRepository.findByRequestType(RequestType.WATER).stream()
                .filter(this::isEligibleSupplyRequest)
                .filter(WaterRequest.class::isInstance)
                .map(WaterRequest.class::cast)
                .toList();
    }

    @Override
    public List<MedicalRequest> getEligibleMedicalRequests() {
        return emergencyRequestRepository.findByRequestType(RequestType.MEDICAL).stream()
                .filter(this::isEligibleSupplyRequest)
                .filter(MedicalRequest.class::isInstance)
                .map(MedicalRequest.class::cast)
                .toList();
    }

    @Override
    public List<EmergencyRequest> getAllEligibleSupplyRequests() {
        return emergencyRequestRepository.findAll().stream()
                .filter(this::isEligibleSupplyRequest)
                .toList();
    }

    @Override
    public Map<Zone, List<EmergencyRequest>> getEligibleRequestsGroupedByZone() {
        return getAllEligibleSupplyRequests().stream()
                .filter(r -> r.getZone() != null)
                .collect(Collectors.groupingBy(
                        EmergencyRequest::getZone,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
    }

    @Override
    public double getCanonicalRequiredQuantity(EmergencyRequest request) {
        if (request instanceof FoodRequest food) {
            return food.getFoodPacketsRequired();
        } else if (request instanceof WaterRequest water) {
            return water.getWaterLitresRequired() != null ? water.getWaterLitresRequired() : 0.0;
        } else if (request instanceof MedicalRequest medical) {
            return medical.getMedicalKitsRequired();
        }
        return 0.0;
    }

    @Override
    public SupplyItemType getSupplyItemType(EmergencyRequest request) {
        if (request instanceof FoodRequest) {
            return SupplyItemType.FOOD_RATIONS;
        } else if (request instanceof WaterRequest) {
            return SupplyItemType.POTABLE_WATER;
        } else if (request instanceof MedicalRequest) {
            return SupplyItemType.MEDICAL_KIT;
        }
        return null;
    }

    @Override
    public boolean isEligibleSupplyRequest(EmergencyRequest request) {
        if (request == null) return false;

        // 1. Must be a supply delivery type (RESCUE and EVACUATION are strictly excluded)
        RequestType type = request.getRequestType();
        if (type != RequestType.FOOD && type != RequestType.WATER && type != RequestType.MEDICAL) {
            return false;
        }

        // 2. Must not be terminal or rejected
        RequestStatus status = request.getStatus();
        if (status == RequestStatus.REJECTED || status == RequestStatus.RESOLVED) {
            return false;
        }

        // 3. Unassessed NEW requests requiring review are ineligible until operator review
        if (status == RequestStatus.NEW && request.isReviewRequired()) {
            return false;
        }

        // 4. Must be assigned to a valid flood zone
        if (request.getZone() == null) {
            return false;
        }

        // 5. Must demand positive quantity
        double demand = getCanonicalRequiredQuantity(request);
        return demand > 0.0;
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
            if (newStatus == RequestStatus.QUEUED && request.getSeverity() != null && !request.isReviewRequired()) {
                priorityManager.enqueue(request);
            }
            return true;
        }

        // If leaving QUEUED, remove from the in-memory priority queue
        if (oldStatus == RequestStatus.QUEUED) {
            priorityManager.remove(requestId);
            registerRollbackReconciliation();
        }

        request.setStatus(newStatus);
        EmergencyRequest saved = emergencyRequestRepository.save(request);

        // If returning to QUEUED, re-enqueue into priority manager
        if (newStatus == RequestStatus.QUEUED && saved.getSeverity() != null && !saved.isReviewRequired()) {
            priorityManager.enqueue(saved);
            registerRollbackReconciliation();
        }

        // Record history audit trail event (F13, F14)
        RequestEvent event = new RequestEvent(
                saved.getRequestId(),
                saved.getCorrelationId(),
                "STATUS_CHANGE",
                oldStatus != null ? oldStatus.name() : "NONE",
                newStatus.name(),
                actor != null ? actor : "SUPPLY_MODULE",
                reason != null ? reason : "Operational status updated by Supply Delivery planner"
        );
        historyRepository.save(event);

        log.info("Transitioned Request #{} from {} to {} (Actor: {}, Reason: {})",
                requestId, oldStatus, newStatus, actor, reason);

        return true;
    }

    @Override
    @Transactional
    public synchronized boolean recordRequestAuditEvent(Long requestId, String action, String actor, String details) {
        if (requestId == null) {
            return false;
        }

        Optional<EmergencyRequest> opt = emergencyRequestRepository.findById(requestId);
        if (opt.isEmpty()) {
            log.warn("Cannot record audit event: Request #{} not found", requestId);
            return false;
        }

        EmergencyRequest request = opt.get();
        String currentStatusStr = request.getStatus() != null ? request.getStatus().name() : "NONE";

        RequestEvent event = new RequestEvent(
                request.getRequestId(),
                request.getCorrelationId(),
                action != null ? action : "SUPPLY_OPERATION",
                currentStatusStr,
                currentStatusStr, // Lifecycle status remains unchanged
                actor != null ? actor : "SUPPLY_MODULE",
                details != null ? details : "Informational supply planning event recorded"
        );
        historyRepository.save(event);

        log.info("Recorded informational audit event for Request #{}: Action={}, Actor={}, Details={}",
                requestId, action, actor, details);

        return true;
    }

    private static final String PRIORITY_RECONCILIATION_SYNC_KEY = "SUPPLY_PRIORITY_RECONCILIATION_SYNC";

    /**
     * Registers a Spring TransactionSynchronization during an active database transaction.
     * If the surrounding database transaction subsequently rolls back, reconciles Person 1's
     * in-memory PriorityManager queue against the committed repository state, restoring
     * QUEUED requests and removing any requests that did not commit to QUEUED.
     */
    private void registerRollbackReconciliation() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            if (!TransactionSynchronizationManager.hasResource(PRIORITY_RECONCILIATION_SYNC_KEY)) {
                TransactionSynchronizationManager.bindResource(PRIORITY_RECONCILIATION_SYNC_KEY, Boolean.TRUE);
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        try {
                            if (status == STATUS_ROLLED_BACK) {
                                log.warn("Surrounding database transaction rolled back. Reconciling in-memory PriorityManager queue with repository.");
                                priorityManager.syncWithRepository();
                            }
                        } catch (Exception e) {
                            log.error("Failed to reconcile PriorityManager queue following transaction rollback: {}", e.getMessage(), e);
                        } finally {
                            TransactionSynchronizationManager.unbindResourceIfPossible(PRIORITY_RECONCILIATION_SYNC_KEY);
                        }
                    }
                });
            }
        }
    }
}


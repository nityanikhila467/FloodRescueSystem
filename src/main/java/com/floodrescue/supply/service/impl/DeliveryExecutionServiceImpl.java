package com.floodrescue.supply.service.impl;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.supply.domain.enums.DeliveryStatus;
import com.floodrescue.supply.domain.enums.DeliveryStopStatus;
import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.DeliveryAuditLog;
import com.floodrescue.supply.domain.model.DeliveryMission;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryRecord;
import com.floodrescue.supply.domain.model.DeliveryStop;
import com.floodrescue.supply.domain.model.DeliveryStopAllocation;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.PlanDepotAllocation;
import com.floodrescue.supply.dto.ActiveSupplyAllocationDTO;
import com.floodrescue.supply.dto.ActiveSupplyMissionMapDTO;
import com.floodrescue.supply.dto.ActiveSupplyStopMapDTO;
import com.floodrescue.supply.dto.SupplyMapMarkerPositionDTO;
import com.floodrescue.supply.dto.DeliveryMissionResponseDTO;
import com.floodrescue.supply.dto.DeliveryRecordResponseDTO;
import com.floodrescue.supply.dto.DeliveryStopResponseDTO;
import com.floodrescue.supply.dto.RecordDeliveryRequestDTO;
import com.floodrescue.supply.dto.StopAllocationResponseDTO;
import com.floodrescue.supply.gateway.SupplyRequestGateway;
import com.floodrescue.supply.repository.DeliveryAuditLogRepository;
import com.floodrescue.supply.repository.DeliveryMissionRepository;
import com.floodrescue.supply.repository.DeliveryPlanRepository;
import com.floodrescue.supply.repository.DeliveryRecordRepository;
import com.floodrescue.supply.repository.DeliveryStopAllocationRepository;
import com.floodrescue.supply.repository.DeliveryStopRepository;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import com.floodrescue.supply.repository.PlanDepotAllocationRepository;
import com.floodrescue.supply.service.DeliveryExecutionService;
import com.floodrescue.supply.service.DepotInventoryService;
import com.floodrescue.supply.service.RoadNetworkService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Production implementation of DeliveryExecutionService.
 * Governs the entire operational lifecycle of supply delivery missions:
 * deliberate dispatch, ordered stop arrivals, verified delivery outcomes, transactional depot deductions,
 * reservation releases, and audited canonical request lifecycle transitions.
 */
@Service
@Transactional
public class DeliveryExecutionServiceImpl implements DeliveryExecutionService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryExecutionServiceImpl.class);

    private final DeliveryMissionRepository deliveryMissionRepository;
    private final DeliveryPlanRepository deliveryPlanRepository;
    private final DeliveryStopRepository deliveryStopRepository;
    private final DeliveryStopAllocationRepository deliveryStopAllocationRepository;
    private final PlanDepotAllocationRepository planDepotAllocationRepository;
    private final DeliveryRecordRepository deliveryRecordRepository;
    private final DeliveryVehicleRepository deliveryVehicleRepository;
    private final DepotInventoryService depotInventoryService;
    private final SupplyRequestGateway supplyRequestGateway;
    private final RoadNetworkService roadNetworkService;
    private final DeliveryAuditLogRepository deliveryAuditLogRepository;

    public DeliveryExecutionServiceImpl(DeliveryMissionRepository deliveryMissionRepository,
                                       DeliveryPlanRepository deliveryPlanRepository,
                                       DeliveryStopRepository deliveryStopRepository,
                                       DeliveryStopAllocationRepository deliveryStopAllocationRepository,
                                       PlanDepotAllocationRepository planDepotAllocationRepository,
                                       DeliveryRecordRepository deliveryRecordRepository,
                                       DeliveryVehicleRepository deliveryVehicleRepository,
                                       DepotInventoryService depotInventoryService,
                                       SupplyRequestGateway supplyRequestGateway,
                                       RoadNetworkService roadNetworkService,
                                       DeliveryAuditLogRepository deliveryAuditLogRepository) {
        this.deliveryMissionRepository = deliveryMissionRepository;
        this.deliveryPlanRepository = deliveryPlanRepository;
        this.deliveryStopRepository = deliveryStopRepository;
        this.deliveryStopAllocationRepository = deliveryStopAllocationRepository;
        this.planDepotAllocationRepository = planDepotAllocationRepository;
        this.deliveryRecordRepository = deliveryRecordRepository;
        this.deliveryVehicleRepository = deliveryVehicleRepository;
        this.depotInventoryService = depotInventoryService;
        this.supplyRequestGateway = supplyRequestGateway;
        this.roadNetworkService = roadNetworkService;
        this.deliveryAuditLogRepository = deliveryAuditLogRepository;
    }

    @Override
    public synchronized DeliveryMissionResponseDTO dispatchPlan(Long planId, String officerName, String notes) {
        if (planId == null) {
            throw new IllegalArgumentException("DeliveryPlan ID cannot be null");
        }

        DeliveryPlan plan = deliveryPlanRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("DeliveryPlan not found with ID: " + planId));

        if (plan.getApprovalStatus() != PlanApprovalStatus.APPROVED) {
            throw new IllegalStateException("Only APPROVED delivery plans can be dispatched. Current status: " + plan.getApprovalStatus());
        }

        DeliveryVehicle vehicle = plan.getAssignedVehicle();
        if (vehicle == null) {
            throw new IllegalStateException("Cannot dispatch delivery plan #" + planId + " without an assigned vehicle");
        }

        if (!vehicle.isActive()) {
            throw new IllegalStateException("Assigned vehicle '" + vehicle.getRegistrationNumber() + "' is inactive and cannot be dispatched");
        }

        // Prevent duplicate missions for the same plan
        if (deliveryMissionRepository.findByDeliveryPlanPlanId(planId).isPresent()) {
            throw new IllegalStateException("A DeliveryMission already exists for DeliveryPlan #" + planId);
        }

        // Verify planned delivery stops exist
        List<DeliveryStop> stops = deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(planId);
        if (stops.isEmpty()) {
            throw new IllegalStateException("DeliveryPlan #" + planId + " contains no delivery stops");
        }

        // Verify valid inventory reservations exist
        List<PlanDepotAllocation> depotAllocs = planDepotAllocationRepository.findByDeliveryPlanPlanId(planId);
        if (depotAllocs.isEmpty()) {
            throw new IllegalStateException("DeliveryPlan #" + planId + " has no depot inventory allocations");
        }
        boolean hasReserved = depotAllocs.stream().anyMatch(PlanDepotAllocation::isReserved);
        if (!hasReserved) {
            throw new IllegalStateException("DeliveryPlan #" + planId + " does not have valid reserved depot inventory");
        }

        // Verify route reachability
        if (plan.getSourceDepot() != null) {
            String connZone = plan.getSourceDepot().getZone() != null ? plan.getSourceDepot().getZone().getZoneName() : "Zone A";
            roadNetworkService.registerLocationIfAbsent(plan.getSourceDepot().getDepotName(), connZone);
        }
        List<Depot> secondaryDepots = new ArrayList<>();
        for (PlanDepotAllocation pda : depotAllocs) {
            if (pda.getDepot() != null) {
                String connZone = pda.getDepot().getZone() != null ? pda.getDepot().getZone().getZoneName() : "Zone A";
                roadNetworkService.registerLocationIfAbsent(pda.getDepot().getDepotName(), connZone);
                if (plan.getSourceDepot() == null || !pda.getDepot().getDepotId().equals(plan.getSourceDepot().getDepotId())) {
                    if (!secondaryDepots.contains(pda.getDepot())) {
                        secondaryDepots.add(pda.getDepot());
                    }
                }
            }
        }

        String sourceLocation = (plan.getSourceDepot() != null) ? plan.getSourceDepot().getDepotName() : "Zone A";
        String currentLoc = sourceLocation;

        for (Depot sec : secondaryDepots) {
            RoadNetworkService.PathResult path = roadNetworkService.findShortestPath(currentLoc, sec.getDepotName());
            if (!path.reachable()) {
                throw new IllegalStateException("Cannot dispatch: Route from '" + currentLoc + "' to secondary depot '" + sec.getDepotName() + "' is blocked or unreachable");
            }
            currentLoc = sec.getDepotName();
        }

        for (DeliveryStop stop : stops) {
            String targetZone = stop.getZone() != null ? stop.getZone().getZoneName() : "Zone A";
            RoadNetworkService.PathResult path = roadNetworkService.findShortestPath(currentLoc, targetZone);
            if (!path.reachable()) {
                throw new IllegalStateException("Cannot dispatch: Route from '" + currentLoc + "' to '" + targetZone + "' is blocked or unreachable");
            }
            currentLoc = targetZone;
        }

        String actor = (officerName != null && !officerName.trim().isEmpty()) ? officerName.trim() : "LOGISTICS_OFFICER";
        String missionNotes = (notes != null && !notes.trim().isEmpty()) ? notes.trim() : "Deliberate dispatch by officer " + actor;

        DeliveryMission mission = new DeliveryMission(plan, missionNotes);
        mission.dispatch(); // Transitions PLANNED -> DISPATCHED, sets dispatchTime
        DeliveryMission savedMission = deliveryMissionRepository.save(mission);

        // Mark assigned vehicle unavailable during execution
        vehicle.setAvailable(false);
        deliveryVehicleRepository.save(vehicle);

        // Canonical Request Transitions at Dispatch (FINDING 1 & FINDING 4):
        // A request should transition to ASSIGNED ONLY when its remaining demand is fully covered
        // by deliveries already completed plus allocations actually dispatched and committed to execution.
        // If only part of its remaining demand is dispatched, preserve the appropriate canonical status (QUEUED)
        // and queue eligibility.
        Map<Long, Double> planRequestAllocations = new HashMap<>();
        for (DeliveryStop stop : stops) {
            List<DeliveryStopAllocation> allocs = deliveryStopAllocationRepository.findByDeliveryStopStopId(stop.getStopId());
            for (DeliveryStopAllocation alloc : allocs) {
                planRequestAllocations.merge(alloc.getRequestId(), alloc.getAllocatedQuantity(), Double::sum);
            }
        }

        for (Map.Entry<Long, Double> entry : planRequestAllocations.entrySet()) {
            Long reqId = entry.getKey();
            Double allocatedInThisPlan = entry.getValue();

            Optional<EmergencyRequest> reqOpt = supplyRequestGateway.getRequestById(reqId);
            if (reqOpt.isPresent()) {
                EmergencyRequest canonicalReq = reqOpt.get();
                SupplyItemType itemType = supplyRequestGateway.getSupplyItemType(canonicalReq);
                double canonicalDemand = supplyRequestGateway.getCanonicalRequiredQuantity(canonicalReq);

                // 1. Confirmed historical deliveries across all missions
                List<DeliveryRecord> priorRecords = deliveryRecordRepository.findByRequestIdAndSupplyItemType(reqId, itemType);
                double confirmedDelivered = priorRecords.stream().mapToDouble(DeliveryRecord::getActualDeliveredQuantity).sum();

                // 2. Active committed undelivered allocations in other dispatched missions
                double otherActiveDispatchedAllocations = computeActiveDispatchedCoverage(reqId, itemType, savedMission.getMissionId());

                // 3. Total committed coverage (historical delivered + other active dispatched + this plan)
                // Note: Approved but undispatched plans are NOT included in otherActiveDispatchedAllocations.
                double totalCommittedCoverage = confirmedDelivered + otherActiveDispatchedAllocations + allocatedInThisPlan;

                RequestStatus currentStatus = canonicalReq.getStatus();

                if (totalCommittedCoverage >= canonicalDemand) {
                    // Fully covered by confirmed deliveries and committed dispatched missions!
                    if (currentStatus == RequestStatus.QUEUED) {
                        boolean transitioned = supplyRequestGateway.transitionRequestStatus(
                                reqId,
                                RequestStatus.ASSIGNED,
                                actor,
                                String.format("Dispatched under DeliveryMission #%d with Vehicle '%s'. Total committed coverage: %.1f / %.1f.",
                                        savedMission.getMissionId(), vehicle.getRegistrationNumber(), totalCommittedCoverage, canonicalDemand)
                        );
                        if (!transitioned) {
                            throw new IllegalStateException(String.format(
                                    "Failed to transition Request #%d to ASSIGNED during dispatch of Mission #%d",
                                    reqId, savedMission.getMissionId()));
                        }
                    } else if (currentStatus == RequestStatus.IN_PROGRESS) {
                        // Request is already active in the field; do not demote backwards to ASSIGNED
                        supplyRequestGateway.recordRequestAuditEvent(
                                reqId,
                                "DISPATCH_REMAINING_ALLOCATION",
                                actor,
                                String.format("Additional allocation of %.1f %s dispatched under Mission #%d. Total committed coverage now 100%% (%.1f / %.1f). Request remains IN_PROGRESS.",
                                        allocatedInThisPlan, itemType, savedMission.getMissionId(), totalCommittedCoverage, canonicalDemand)
                        );
                    }
                } else {
                    // Partially allocated / committed; request must NOT transition to ASSIGNED; remains QUEUED
                    supplyRequestGateway.recordRequestAuditEvent(
                            reqId,
                            "DISPATCH_PARTIAL_ALLOCATION",
                            actor,
                            String.format("DeliveryMission #%d dispatched with partial allocation (%.1f in this plan, total committed %.1f / %.1f). Request remains %s in PriorityManager.",
                                    savedMission.getMissionId(), allocatedInThisPlan, totalCommittedCoverage, canonicalDemand, currentStatus)
                    );
                }
            }
        }

        log.info("Dispatched DeliveryMission #{} for Plan #{} with vehicle '{}' by officer '{}'",
                savedMission.getMissionId(), planId, vehicle.getRegistrationNumber(), actor);

        return toMissionDTO(savedMission);
    }

    @Override
    public synchronized DeliveryMissionResponseDTO startMission(Long missionId, String officerName) {
        DeliveryMission mission = requireMission(missionId);
        mission.markInTransit();
        DeliveryMission saved = deliveryMissionRepository.save(mission);

        String actor = (officerName != null && !officerName.trim().isEmpty()) ? officerName.trim() : "LOGISTICS_OPERATOR";
        log.info("DeliveryMission #{} entered IN_TRANSIT by operator '{}'", missionId, actor);
        return toMissionDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DeliveryMissionResponseDTO> getMissionById(Long missionId) {
        if (missionId == null) return Optional.empty();
        return deliveryMissionRepository.findById(missionId).map(this::toMissionDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DeliveryMissionResponseDTO> getMissionByPlanId(Long planId) {
        if (planId == null) return Optional.empty();
        return deliveryMissionRepository.findByDeliveryPlanPlanId(planId).map(this::toMissionDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeliveryMissionResponseDTO> getAllMissions() {
        return deliveryMissionRepository.findAll().stream().map(this::toMissionDTO).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeliveryMissionResponseDTO> getMissionsByStatus(DeliveryStatus status) {
        if (status == null) return getAllMissions();
        return deliveryMissionRepository.findByDeliveryStatus(status).stream().map(this::toMissionDTO).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeliveryStopResponseDTO> getMissionStops(Long missionId) {
        DeliveryMission mission = requireMission(missionId);
        Long planId = mission.getPlanId();
        List<DeliveryStop> stops = deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(planId);
        return stops.stream().map(this::toStopDTO).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DeliveryStopResponseDTO getMissionStopById(Long missionId, Long stopId) {
        DeliveryMission mission = requireMission(missionId);
        DeliveryStop stop = requireStop(stopId);
        if (!stop.getDeliveryPlan().getPlanId().equals(mission.getPlanId())) {
            throw new IllegalArgumentException("Stop #" + stopId + " does not belong to Mission #" + missionId);
        }
        return toStopDTO(stop);
    }

    @Override
    public synchronized DeliveryStopResponseDTO markStopArrived(Long missionId, Long stopId, String officerName) {
        DeliveryMission mission = requireMission(missionId);
        DeliveryStop stop = requireStop(stopId);

        if (!stop.getDeliveryPlan().getPlanId().equals(mission.getPlanId())) {
            throw new IllegalArgumentException("Stop #" + stopId + " does not belong to Mission #" + missionId);
        }

        if (mission.getDeliveryStatus() == DeliveryStatus.DELIVERED || mission.getDeliveryStatus() == DeliveryStatus.CANCELLED) {
            throw new IllegalStateException("Cannot arrive at stops for a terminal mission (status: " + mission.getDeliveryStatus() + ")");
        }

        // If mission was DISPATCHED, moving to first stop milestone automatically activates IN_TRANSIT
        if (mission.getDeliveryStatus() == DeliveryStatus.DISPATCHED) {
            mission.markInTransit();
            deliveryMissionRepository.save(mission);
        }

        if (stop.getStatus() != DeliveryStopStatus.PENDING) {
            throw new IllegalStateException("Stop #" + stopId + " is already in status " + stop.getStatus() + "; only PENDING stops can be marked ARRIVED");
        }

        // Sequencing validation: All earlier stops must be DELIVERED or FAILED
        List<DeliveryStop> allStops = deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(mission.getPlanId());
        for (DeliveryStop earlierStop : allStops) {
            if (earlierStop.getStopSequence() < stop.getStopSequence()) {
                if (earlierStop.getStatus() != DeliveryStopStatus.DELIVERED && earlierStop.getStatus() != DeliveryStopStatus.FAILED) {
                    throw new IllegalStateException(String.format(
                            "Cannot arrive at Stop #%d (%s) before earlier Stop #%d is completed. Earlier status: %s",
                            stop.getStopSequence(), stop.getZone() != null ? stop.getZone().getZoneName() : "Zone",
                            earlierStop.getStopSequence(), earlierStop.getStatus()));
                }
            }
        }

        stop.setStatus(DeliveryStopStatus.ARRIVED);
        stop.setActualArrivalTime(LocalDateTime.now());
        DeliveryStop savedStop = deliveryStopRepository.save(stop);

        String actor = (officerName != null && !officerName.trim().isEmpty()) ? officerName.trim() : "LOGISTICS_OPERATOR";

        // Transition requests allocated at this stop to IN_PROGRESS when field delivery begins (FINDING 2 & FINDING 4)
        // Handles both ASSIGNED (fully covered) and QUEUED (partially covered) requests allocated at this stop.
        // Does NOT transition requests with no allocation at this stop.
        // Does NOT transition RESOLVED or REJECTED requests.
        List<DeliveryStopAllocation> allocs = deliveryStopAllocationRepository.findByDeliveryStopStopId(stopId);
        for (DeliveryStopAllocation alloc : allocs) {
            Optional<EmergencyRequest> reqOpt = supplyRequestGateway.getRequestById(alloc.getRequestId());
            if (reqOpt.isPresent()) {
                RequestStatus currentStatus = reqOpt.get().getStatus();
                if (currentStatus == RequestStatus.ASSIGNED || currentStatus == RequestStatus.QUEUED) {
                    boolean transitioned = supplyRequestGateway.transitionRequestStatus(
                            alloc.getRequestId(),
                            RequestStatus.IN_PROGRESS,
                            actor,
                            String.format("Field delivery commenced at Stop #%d (%s) under DeliveryMission #%d",
                                    stop.getStopSequence(), stop.getZone() != null ? stop.getZone().getZoneName() : "Zone", missionId)
                    );
                    if (!transitioned) {
                        throw new IllegalStateException(String.format(
                                "Failed to transition Request #%d from %s to IN_PROGRESS upon arrival at Stop #%d under Mission #%d",
                                alloc.getRequestId(), currentStatus, stop.getStopSequence(), missionId));
                    }
                }
            }
        }

        log.info("DeliveryMission #{} arrived at Stop #{}: {} by '{}'",
                missionId, stop.getStopSequence(), stop.getZone() != null ? stop.getZone().getZoneName() : "Zone", actor);

        return toStopDTO(savedStop);
    }

    @Override
    public synchronized DeliveryRecordResponseDTO recordDelivery(Long missionId, Long stopId, RecordDeliveryRequestDTO request) {
        if (request == null) {
            throw new IllegalArgumentException("Record delivery request payload cannot be null");
        }
        if (request.getRequestId() == null) {
            throw new IllegalArgumentException("Canonical requestId cannot be null");
        }
        if (request.getSupplyItemType() == null) {
            throw new IllegalArgumentException("SupplyItemType cannot be null");
        }
        if (Double.isNaN(request.getActualDeliveredQuantity()) || Double.isInfinite(request.getActualDeliveredQuantity())
                || request.getActualDeliveredQuantity() <= 0.0) {
            throw new IllegalArgumentException("Actual delivered quantity must be a positive finite number: " + request.getActualDeliveredQuantity());
        }

        DeliveryMission mission = requireMission(missionId);
        DeliveryStop stop = requireStop(stopId);

        if (!stop.getDeliveryPlan().getPlanId().equals(mission.getPlanId())) {
            throw new IllegalArgumentException("Stop #" + stopId + " does not belong to Mission #" + missionId);
        }

        if (stop.getStatus() != DeliveryStopStatus.ARRIVED) {
            throw new IllegalStateException("Deliveries can only be recorded when the stop is in ARRIVED status. Current stop status: " + stop.getStatus());
        }

        // Validate that request belongs to this delivery stop
        List<DeliveryStopAllocation> stopAllocs = deliveryStopAllocationRepository.findByDeliveryStopStopId(stopId);
        DeliveryStopAllocation matchingAlloc = stopAllocs.stream()
                .filter(a -> a.getRequestId().equals(request.getRequestId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Request #" + request.getRequestId() + " is not allocated at Stop #" + stopId));

        // Validate supply item type matches the allocation
        if (matchingAlloc.getSupplyItemType() != request.getSupplyItemType()) {
            throw new IllegalArgumentException(String.format("Delivered supply type %s does not match allocated supply type %s for Request #%d",
                    request.getSupplyItemType(), matchingAlloc.getSupplyItemType(), request.getRequestId()));
        }

        // FINDING 5: Accidental duplicate delivery submission prevention (single-drop architecture).
        // A single delivery record is permitted per (stop, request, supplyItemType) to ensure verified finality
        // of each stop allocation and prevent duplicate inventory deductions.
        List<DeliveryRecord> existingStopRecords = deliveryRecordRepository.findByDeliveryStopStopId(stopId);
        boolean duplicate = existingStopRecords.stream()
                .anyMatch(r -> r.getRequestId().equals(request.getRequestId()) && r.getSupplyItemType() == request.getSupplyItemType());
        if (duplicate) {
            throw new IllegalStateException("Delivery has already been recorded for Request #" + request.getRequestId() +
                    " (" + request.getSupplyItemType() + ") at Stop #" + stopId + ". A delivery stop allocation is finalized upon recording (single-drop architecture).");
        }

        // Validate delivered quantity does not exceed the planned allocation for this stop
        if (request.getActualDeliveredQuantity() > matchingAlloc.getAllocatedQuantity()) {
            throw new IllegalArgumentException(String.format("Delivered quantity (%.1f) exceeds planned stop allocation (%.1f) for Request #%d",
                    request.getActualDeliveredQuantity(), matchingAlloc.getAllocatedQuantity(), request.getRequestId()));
        }

        // Validate cumulative deliveries do not exceed original canonical demand
        EmergencyRequest canonicalReq = supplyRequestGateway.getRequestById(request.getRequestId())
                .orElseThrow(() -> new IllegalArgumentException("Canonical emergency request not found with ID: " + request.getRequestId()));
        double canonicalDemand = supplyRequestGateway.getCanonicalRequiredQuantity(canonicalReq);

        List<DeliveryRecord> previousRecords = deliveryRecordRepository.findByRequestIdAndSupplyItemType(
                request.getRequestId(), request.getSupplyItemType());
        double priorDelivered = previousRecords.stream().mapToDouble(DeliveryRecord::getActualDeliveredQuantity).sum();
        double proposedCumulative = priorDelivered + request.getActualDeliveredQuantity();

        if (proposedCumulative > canonicalDemand) {
            throw new IllegalArgumentException(String.format(
                    "Delivered quantity %.1f exceeds remaining canonical demand %.1f (Original: %.1f, Previously Delivered: %.1f)",
                    request.getActualDeliveredQuantity(), (canonicalDemand - priorDelivered), canonicalDemand, priorDelivered));
        }

        String operator = (request.getRecordedBy() != null && !request.getRecordedBy().trim().isEmpty())
                ? request.getRecordedBy().trim() : "LOGISTICS_OPERATOR";

        // FINDING 6: Transactional Inventory Deduction & Overflow Guard.
        // Deduct delivered quantity from reserved depot stock belonging to the plan's source allocations.
        // Never save a delivery record if the reserved depot inventory cannot cover the full actual delivered quantity.
        List<PlanDepotAllocation> planDepotAllocs = planDepotAllocationRepository.findByDeliveryPlanPlanId(mission.getPlanId());
        double remainingToDeduct = request.getActualDeliveredQuantity();

        for (PlanDepotAllocation pda : planDepotAllocs) {
            if (remainingToDeduct <= 0.0) break;
            if (pda.getSupplyItemType() == request.getSupplyItemType() && pda.isReserved() && pda.getRemainingReservedQuantity() > 0.0) {
                double chunk = Math.min(remainingToDeduct, pda.getRemainingReservedQuantity());
                depotInventoryService.deductStock(pda.getDepot().getDepotId(), pda.getSupplyItemType(), chunk);
                pda.setDeductedQuantity(pda.getDeductedQuantity() + chunk);
                planDepotAllocationRepository.save(pda);
                remainingToDeduct -= chunk;
            }
        }

        if (remainingToDeduct > 0.0) {
            throw new IllegalStateException(String.format(
                    "Insufficient reserved depot stock in Plan #%d to deduct delivery of %.1f %s (uncovered remainder: %.1f). Operation aborted.",
                    mission.getPlanId(), request.getActualDeliveredQuantity(), request.getSupplyItemType(), remainingToDeduct));
        }

        // Persist verified DeliveryRecord ONLY after inventory deduction is fully validated and completed
        DeliveryRecord record = new DeliveryRecord(
                mission,
                stop,
                request.getRequestId(),
                request.getSupplyItemType(),
                matchingAlloc.getAllocatedQuantity(),
                request.getActualDeliveredQuantity(),
                operator,
                request.getNotes()
        );
        DeliveryRecord savedRecord = deliveryRecordRepository.save(record);

        // Canonical Request Lifecycle Transition (FINDING 4):
        // Transition to RESOLVED ONLY when cumulative deliveries satisfy full canonical demand.
        // Partial deliveries maintain IN_PROGRESS status and record an informational audit event.
        if (proposedCumulative >= canonicalDemand) {
            boolean transitioned = supplyRequestGateway.transitionRequestStatus(
                    request.getRequestId(),
                    RequestStatus.RESOLVED,
                    operator,
                    String.format("Relief supplies fully delivered (%.1f %s across missions). Incident resolved.",
                            proposedCumulative, request.getSupplyItemType())
            );
            if (!transitioned) {
                throw new IllegalStateException(String.format(
                        "Failed to transition Request #%d to RESOLVED after delivery of %.1f %s under Mission #%d",
                        request.getRequestId(), request.getActualDeliveredQuantity(), request.getSupplyItemType(), missionId));
            }
        } else {
            supplyRequestGateway.recordRequestAuditEvent(
                    request.getRequestId(),
                    "PARTIAL_DELIVERY_RECORDED",
                    operator,
                    String.format("Partial delivery confirmed: %.1f %s delivered (Cumulative: %.1f / %.1f). Outstanding: %.1f. Request remains IN_PROGRESS.",
                            request.getActualDeliveredQuantity(), request.getSupplyItemType(),
                            proposedCumulative, canonicalDemand, (canonicalDemand - proposedCumulative))
            );
        }

        log.info("Recorded delivery for Request #{}: delivered {} {} at Stop #{} under Mission #{}",
                request.getRequestId(), request.getActualDeliveredQuantity(), request.getSupplyItemType(), stopId, missionId);

        return toRecordDTO(savedRecord);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeliveryRecordResponseDTO> getStopDeliveryRecords(Long missionId, Long stopId) {
        requireMission(missionId);
        requireStop(stopId);
        return deliveryRecordRepository.findByDeliveryStopStopId(stopId).stream().map(this::toRecordDTO).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeliveryRecordResponseDTO> getMissionDeliveryRecords(Long missionId) {
        requireMission(missionId);
        return deliveryRecordRepository.findByDeliveryMissionMissionId(missionId).stream().map(this::toRecordDTO).toList();
    }

    @Override
    public synchronized DeliveryStopResponseDTO markStopDelivered(Long missionId, Long stopId, String officerName) {
        DeliveryMission mission = requireMission(missionId);
        DeliveryStop stop = requireStop(stopId);

        if (!stop.getDeliveryPlan().getPlanId().equals(mission.getPlanId())) {
            throw new IllegalArgumentException("Stop #" + stopId + " does not belong to Mission #" + missionId);
        }

        if (stop.getStatus() != DeliveryStopStatus.ARRIVED) {
            throw new IllegalStateException("Only ARRIVED stops can be marked DELIVERED. Current stop status: " + stop.getStatus());
        }

        // Stops cannot be marked DELIVERED before delivery records are saved
        List<DeliveryRecord> records = deliveryRecordRepository.findByDeliveryStopStopId(stopId);
        if (records.isEmpty()) {
            throw new IllegalStateException("Cannot mark Stop #" + stopId + " DELIVERED before verified delivery records have been saved");
        }

        // Release any unfulfilled reserved stock for this stop (if planned > delivered)
        List<DeliveryStopAllocation> stopAllocs = deliveryStopAllocationRepository.findByDeliveryStopStopId(stopId);
        for (DeliveryStopAllocation alloc : stopAllocs) {
            double deliveredAtStop = records.stream()
                    .filter(r -> r.getRequestId().equals(alloc.getRequestId()) && r.getSupplyItemType() == alloc.getSupplyItemType())
                    .mapToDouble(DeliveryRecord::getActualDeliveredQuantity)
                    .sum();
            double undeliveredAtStop = Math.max(0.0, alloc.getAllocatedQuantity() - deliveredAtStop);

            if (undeliveredAtStop > 0.0) {
                releasePlanReservedStock(mission.getPlanId(), alloc.getSupplyItemType(), undeliveredAtStop);
            }
        }

        stop.setStatus(DeliveryStopStatus.DELIVERED);
        DeliveryStop savedStop = deliveryStopRepository.save(stop);

        String actor = (officerName != null && !officerName.trim().isEmpty()) ? officerName.trim() : "LOGISTICS_OFFICER";
        log.info("Stop #{} ({}) marked DELIVERED under Mission #{} by '{}'",
                stop.getStopSequence(), stop.getZone() != null ? stop.getZone().getZoneName() : "Zone", missionId, actor);

        return toStopDTO(savedStop);
    }

    @Override
    public synchronized DeliveryStopResponseDTO markStopFailed(Long missionId, Long stopId, String reason, String officerName) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Failure reason is mandatory when marking a delivery stop as FAILED");
        }

        DeliveryMission mission = requireMission(missionId);
        DeliveryStop stop = requireStop(stopId);

        if (!stop.getDeliveryPlan().getPlanId().equals(mission.getPlanId())) {
            throw new IllegalArgumentException("Stop #" + stopId + " does not belong to Mission #" + missionId);
        }

        if (stop.getStatus() == DeliveryStopStatus.DELIVERED || stop.getStatus() == DeliveryStopStatus.FAILED) {
            throw new IllegalStateException("Terminal stops cannot be marked FAILED. Current status: " + stop.getStatus());
        }

        String actor = (officerName != null && !officerName.trim().isEmpty()) ? officerName.trim() : "LOGISTICS_OFFICER";

        // 1. Release unfulfilled reserved stock for this failed stop
        List<DeliveryStopAllocation> stopAllocs = deliveryStopAllocationRepository.findByDeliveryStopStopId(stopId);
        List<DeliveryRecord> existingRecords = deliveryRecordRepository.findByDeliveryStopStopId(stopId);

        Map<SupplyItemType, Double> releasedStockByItem = new LinkedHashMap<>();
        double totalPlannedQty = 0.0;
        double totalDeliveredQty = 0.0;

        for (DeliveryStopAllocation alloc : stopAllocs) {
            totalPlannedQty += alloc.getAllocatedQuantity();
            double deliveredAtStop = existingRecords.stream()
                    .filter(r -> r.getRequestId().equals(alloc.getRequestId()) && r.getSupplyItemType() == alloc.getSupplyItemType())
                    .mapToDouble(DeliveryRecord::getActualDeliveredQuantity)
                    .sum();
            totalDeliveredQty += deliveredAtStop;
            double undeliveredAtStop = Math.max(0.0, alloc.getAllocatedQuantity() - deliveredAtStop);

            if (undeliveredAtStop > 0.0) {
                releasePlanReservedStock(mission.getPlanId(), alloc.getSupplyItemType(), undeliveredAtStop);
                releasedStockByItem.merge(alloc.getSupplyItemType(), undeliveredAtStop, Double::sum);
            }
        }
        double totalUndeliveredQty = Math.max(0.0, totalPlannedQty - totalDeliveredQty);

        // 2. Mark stop status as FAILED and persist
        stop.setStatus(DeliveryStopStatus.FAILED);
        stop.setNotes((stop.getNotes() != null ? stop.getNotes() + "\n" : "") + "Failure Reason: " + reason.trim());
        DeliveryStop savedStop = deliveryStopRepository.save(stop);

        // 3. Reconcile affected requests: compute outstanding demand and check active mission coverage
        Set<Long> processedReqIds = new HashSet<>();
        for (DeliveryStopAllocation alloc : stopAllocs) {
            Long reqId = alloc.getRequestId();
            if (reqId == null || processedReqIds.contains(reqId)) continue;
            processedReqIds.add(reqId);

            Optional<EmergencyRequest> reqOpt = supplyRequestGateway.getRequestById(reqId);
            if (reqOpt.isEmpty()) continue;
            EmergencyRequest req = reqOpt.get();

            // Do not requeue requests that are already RESOLVED or REJECTED
            if (req.getStatus() == RequestStatus.RESOLVED || req.getStatus() == RequestStatus.REJECTED) {
                log.info("Request #{} is in terminal status {} - skipping re-queue after stop failure", reqId, req.getStatus());
                continue;
            }

            SupplyItemType itemType = alloc.getSupplyItemType();
            double canonicalDemand = supplyRequestGateway.getCanonicalRequiredQuantity(req);
            if (canonicalDemand <= 0.0) {
                canonicalDemand = alloc.getAllocatedQuantity();
            }

            List<DeliveryRecord> allDeliv = deliveryRecordRepository.findByRequestIdAndSupplyItemType(reqId, itemType);
            double cumulativeDelivered = allDeliv.stream()
                    .mapToDouble(DeliveryRecord::getActualDeliveredQuantity)
                    .sum();
            double outstandingDemand = Math.max(0.0, canonicalDemand - cumulativeDelivered);

            if (outstandingDemand <= 0.0) {
                // If cumulative deliveries already satisfy canonical demand, resolve it
                supplyRequestGateway.transitionRequestStatus(
                        reqId,
                        RequestStatus.RESOLVED,
                        actor,
                        "Delivery stop marked failed, but request is already fully fulfilled by verified deliveries"
                );
                continue;
            }

            // Check if other active missions/stops cover the remaining outstanding demand
            double otherActiveCoverage = computeActiveDispatchedCoverageExcludingStop(reqId, itemType, stopId);

            if (otherActiveCoverage >= outstandingDemand) {
                // Request is already covered by other active mission(s); keep in current active status and log event
                log.info("Request #{} remains in status {} after failure of Stop #{} because active mission(s) cover remaining demand (coverage: {}, outstanding: {})",
                        reqId, req.getStatus(), stopId, otherActiveCoverage, outstandingDemand);
                supplyRequestGateway.recordRequestAuditEvent(
                        reqId,
                        "STOP_FAILED_COVERED_BY_OTHER",
                        actor,
                        String.format("Stop #%d failed (%s), but Request #%d remains covered by active mission(s) (coverage %.1f >= outstanding %.1f)",
                                stop.getStopSequence(), reason.trim(), reqId, otherActiveCoverage, outstandingDemand)
                );
            } else {
                // Return unresolved request to QUEUED
                boolean transitioned = supplyRequestGateway.transitionRequestStatus(
                        reqId,
                        RequestStatus.QUEUED,
                        actor,
                        String.format("Delivery stop failed (%s). Re-queued for planning.", reason.trim())
                );
                if (!transitioned) {
                    throw new IllegalStateException(String.format(
                            "Failed to return Request #%d to QUEUED upon failure of Stop #%d under Mission #%d",
                            reqId, stop.getStopSequence(), missionId));
                }
            }
        }

        // 4. Create authoritative DeliveryAuditLog record
        String releasedStockDesc = releasedStockByItem.isEmpty() ? "0.0"
                : releasedStockByItem.entrySet().stream()
                .map(e -> e.getValue() + " " + e.getKey().name())
                .collect(Collectors.joining(", "));

        String zoneName = stop.getZone() != null ? stop.getZone().getZoneName() : "Unknown Zone";
        Integer zoneId = stop.getZone() != null ? stop.getZone().getZoneId() : null;
        List<Long> requestIds = stopAllocs.stream().map(DeliveryStopAllocation::getRequestId).distinct().toList();

        String details = String.format("Mission #%d, Plan #%d, Stop #%d (Seq %d, Zone: %s [ID: %s]), Request(s): %s. Planned: %.1f, Delivered: %.1f, Undelivered: %.1f. Stock Released: %s. Reason: %s",
                missionId, mission.getPlanId(), stopId, stop.getStopSequence(),
                zoneName, (zoneId != null ? zoneId.toString() : "-"),
                requestIds, totalPlannedQty, totalDeliveredQty, totalUndeliveredQty,
                releasedStockDesc, reason.trim());

        DeliveryAuditLog auditLog = new DeliveryAuditLog(
                mission.getPlanId(),
                null,
                "DELIVERY_STOP_FAILED",
                reason.trim(),
                actor,
                details
        );
        deliveryAuditLogRepository.save(auditLog);

        log.info("Stop #{} ({}) marked FAILED under Mission #{} by '{}'. Reason: {}. Released Stock: {}",
                stop.getStopSequence(), zoneName, missionId, actor, reason.trim(), releasedStockDesc);

        return toStopDTO(savedStop);
    }

    @Override
    public synchronized DeliveryMissionResponseDTO completeMission(Long missionId, String officerName) {
        DeliveryMission mission = requireMission(missionId);

        if (mission.getDeliveryStatus() == DeliveryStatus.DELIVERED || mission.getDeliveryStatus() == DeliveryStatus.CANCELLED) {
            throw new IllegalStateException("Mission #" + missionId + " has already terminated with status " + mission.getDeliveryStatus());
        }

        List<DeliveryStop> stops = deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(mission.getPlanId());
        for (DeliveryStop stop : stops) {
            if (stop.getStatus() != DeliveryStopStatus.DELIVERED && stop.getStatus() != DeliveryStopStatus.FAILED) {
                throw new IllegalStateException(String.format(
                        "Cannot complete Mission #%d: Stop #%d (%s) is still in status %s. All stops must be DELIVERED or FAILED.",
                        missionId, stop.getStopSequence(), stop.getZone() != null ? stop.getZone().getZoneName() : "Zone", stop.getStatus()));
            }
        }

        mission.complete(); // Transitions status -> DELIVERED, sets completionTime
        DeliveryMission savedMission = deliveryMissionRepository.save(mission);

        // Release delivery vehicle back to available pool
        DeliveryPlan plan = mission.getDeliveryPlan();
        if (plan != null && plan.getAssignedVehicle() != null) {
            DeliveryVehicle vehicle = plan.getAssignedVehicle();
            vehicle.setAvailable(true);
            deliveryVehicleRepository.save(vehicle);
        }

        // Transition plan approval status to COMPLETED
        if (plan != null) {
            plan.setApprovalStatus(PlanApprovalStatus.COMPLETED);
            deliveryPlanRepository.save(plan);
        }

        // Release any residual unused depot reservations belonging to the plan
        releaseAllResidualPlanReservations(mission.getPlanId());

        String actor = (officerName != null && !officerName.trim().isEmpty()) ? officerName.trim() : "LOGISTICS_OFFICER";

        // Inspect all requests served by this completed mission (FINDING 3 & FINDING 4)
        Set<Long> servedRequestIds = new LinkedHashSet<>();
        for (DeliveryStop stop : stops) {
            List<DeliveryStopAllocation> allocs = deliveryStopAllocationRepository.findByDeliveryStopStopId(stop.getStopId());
            for (DeliveryStopAllocation alloc : allocs) {
                servedRequestIds.add(alloc.getRequestId());
            }
        }

        for (Long reqId : servedRequestIds) {
            Optional<EmergencyRequest> reqOpt = supplyRequestGateway.getRequestById(reqId);
            if (reqOpt.isEmpty()) continue;

            EmergencyRequest canonicalReq = reqOpt.get();
            RequestStatus currentStatus = canonicalReq.getStatus();

            // Never re-queue RESOLVED or REJECTED requests
            if (currentStatus == RequestStatus.RESOLVED || currentStatus == RequestStatus.REJECTED) {
                continue;
            }

            SupplyItemType itemType = supplyRequestGateway.getSupplyItemType(canonicalReq);
            double canonicalDemand = supplyRequestGateway.getCanonicalRequiredQuantity(canonicalReq);

            List<DeliveryRecord> records = deliveryRecordRepository.findByRequestIdAndSupplyItemType(reqId, itemType);
            double cumulativeDelivered = records.stream().mapToDouble(DeliveryRecord::getActualDeliveredQuantity).sum();

            if (cumulativeDelivered >= canonicalDemand) {
                // If cumulative confirmed delivery satisfies original demand, ensure it is RESOLVED
                if (currentStatus != RequestStatus.RESOLVED) {
                    boolean transitioned = supplyRequestGateway.transitionRequestStatus(
                            reqId,
                            RequestStatus.RESOLVED,
                            actor,
                            String.format("Relief supplies fully delivered upon Mission #%d completion (%.1f / %.1f %s).",
                                    missionId, cumulativeDelivered, canonicalDemand, itemType)
                    );
                    if (!transitioned) {
                        throw new IllegalStateException(String.format(
                                "Failed to transition Request #%d to RESOLVED upon completion of Mission #%d",
                                reqId, missionId));
                    }
                }
            } else {
                // Request remains partially fulfilled. Outstanding quantity must remain eligible for future supply planning.
                double outstandingDemand = canonicalDemand - cumulativeDelivered;

                // Check if another active dispatched mission is already covering the outstanding quantity
                double otherActiveCoverage = computeActiveDispatchedCoverage(reqId, itemType, missionId);

                if (otherActiveCoverage >= outstandingDemand) {
                    // Do not re-queue a request whose remaining demand is already covered by another active dispatched mission.
                    supplyRequestGateway.recordRequestAuditEvent(
                            reqId,
                            "MISSION_COMPLETED_PARTIAL_COVERED",
                            actor,
                            String.format("Mission #%d completed (%.1f / %.1f delivered). Remaining %.1f is covered by other active missions. Request remains %s.",
                                    missionId, cumulativeDelivered, canonicalDemand, outstandingDemand, currentStatus)
                    );
                } else {
                    // If no other active dispatched mission is covering the outstanding quantity, return request to QUEUED
                    boolean transitioned = supplyRequestGateway.transitionRequestStatus(
                            reqId,
                            RequestStatus.QUEUED,
                            actor,
                            String.format("Mission #%d completed with partial delivery (%.1f / %.1f %s delivered). Remaining demand re-queued for planning.",
                                    missionId, cumulativeDelivered, canonicalDemand, itemType)
                    );
                    if (!transitioned) {
                        throw new IllegalStateException(String.format(
                                "Failed to return partially fulfilled Request #%d to QUEUED upon completion of Mission #%d",
                                reqId, missionId));
                    }
                }
            }
        }

        log.info("DeliveryMission #{} successfully completed by officer '{}'", missionId, actor);

        return toMissionDTO(savedMission);
    }

    @Override
    public synchronized DeliveryMissionResponseDTO cancelMission(Long missionId, String reason, String officerName) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Cancellation reason is mandatory when cancelling a delivery mission");
        }

        DeliveryMission mission = requireMission(missionId);

        if (mission.getDeliveryStatus() == DeliveryStatus.DELIVERED || mission.getDeliveryStatus() == DeliveryStatus.CANCELLED) {
            throw new IllegalStateException("Terminal mission #" + missionId + " cannot be cancelled (status: " + mission.getDeliveryStatus() + ")");
        }

        mission.cancel(reason); // Transitions status -> CANCELLED, appends reason to notes
        DeliveryMission savedMission = deliveryMissionRepository.save(mission);

        // Release delivery vehicle back to available pool
        DeliveryPlan plan = mission.getDeliveryPlan();
        if (plan != null && plan.getAssignedVehicle() != null) {
            DeliveryVehicle vehicle = plan.getAssignedVehicle();
            vehicle.setAvailable(true);
            deliveryVehicleRepository.save(vehicle);
        }

        // Transition plan approval status to CANCELLED
        if (plan != null) {
            plan.setApprovalStatus(PlanApprovalStatus.CANCELLED);
            deliveryPlanRepository.save(plan);
        }

        // Release ALL residual warehouse reservations belonging to the plan
        releaseAllResidualPlanReservations(mission.getPlanId());

        String actor = (officerName != null && !officerName.trim().isEmpty()) ? officerName.trim() : "LOGISTICS_OFFICER";

        // Re-queue unfulfilled canonical requests (FINDING 4)
        List<DeliveryStop> stops = deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(mission.getPlanId());
        for (DeliveryStop stop : stops) {
            List<DeliveryStopAllocation> allocs = deliveryStopAllocationRepository.findByDeliveryStopStopId(stop.getStopId());
            for (DeliveryStopAllocation alloc : allocs) {
                Optional<EmergencyRequest> reqOpt = supplyRequestGateway.getRequestById(alloc.getRequestId());
                if (reqOpt.isPresent() && reqOpt.get().getStatus() != RequestStatus.RESOLVED && reqOpt.get().getStatus() != RequestStatus.REJECTED) {
                    boolean transitioned = supplyRequestGateway.transitionRequestStatus(
                            alloc.getRequestId(),
                            RequestStatus.QUEUED,
                            actor,
                            String.format("Mission #%d cancelled (%s). Re-queued for planning.", missionId, reason.trim())
                    );
                    if (!transitioned) {
                        throw new IllegalStateException(String.format(
                                "Failed to return Request #%d to QUEUED upon cancellation of Mission #%d",
                                alloc.getRequestId(), missionId));
                    }
                }
            }
        }

        log.info("DeliveryMission #{} cancelled by officer '{}'. Reason: {}", missionId, actor, reason.trim());

        return toMissionDTO(savedMission);
    }

    /**
     * Computes total committed undelivered allocation across other active dispatched missions.
     * Prevents double-counting by:
     * - Only considering missions with status DISPATCHED or IN_TRANSIT (excluding excludeMissionId).
     * - Only considering uncompleted stops (PENDING or ARRIVED).
     * - Subtracting any confirmed delivered quantity already recorded at that stop for that request.
     */
    private double computeActiveDispatchedCoverage(Long reqId, SupplyItemType itemType, Long excludeMissionId) {
        return computeActiveDispatchedCoverage(reqId, itemType, excludeMissionId, null);
    }

    private double computeActiveDispatchedCoverageExcludingStop(Long reqId, SupplyItemType itemType, Long excludeStopId) {
        return computeActiveDispatchedCoverage(reqId, itemType, null, excludeStopId);
    }

    private double computeActiveDispatchedCoverage(Long reqId, SupplyItemType itemType, Long excludeMissionId, Long excludeStopId) {
        if (reqId == null || itemType == null) return 0.0;

        List<DeliveryMission> allMissions = deliveryMissionRepository.findAll();
        double activeDispatchedAllocations = 0.0;

        for (DeliveryMission otherMission : allMissions) {
            if (excludeMissionId != null && otherMission.getMissionId().equals(excludeMissionId)) {
                continue;
            }
            if (otherMission.getDeliveryPlan() == null) {
                continue;
            }
            if (otherMission.getDeliveryStatus() == DeliveryStatus.DISPATCHED
                    || otherMission.getDeliveryStatus() == DeliveryStatus.IN_TRANSIT) {
                List<DeliveryStop> otherStops = deliveryStopRepository
                        .findByDeliveryPlanPlanIdOrderByStopSequenceAsc(otherMission.getPlanId());
                for (DeliveryStop otherStop : otherStops) {
                    if (excludeStopId != null && otherStop.getStopId().equals(excludeStopId)) {
                        continue;
                    }
                    if (otherStop.getStatus() == DeliveryStopStatus.PENDING
                            || otherStop.getStatus() == DeliveryStopStatus.ARRIVED) {
                        List<DeliveryStopAllocation> otherAllocs = deliveryStopAllocationRepository
                                .findByDeliveryStopStopId(otherStop.getStopId());
                        for (DeliveryStopAllocation oa : otherAllocs) {
                            if (oa.getRequestId().equals(reqId) && oa.getSupplyItemType() == itemType) {
                                double deliveredAtStop = deliveryRecordRepository
                                        .findByDeliveryStopStopId(otherStop.getStopId()).stream()
                                        .filter(r -> r.getRequestId().equals(reqId) && r.getSupplyItemType() == itemType)
                                        .mapToDouble(DeliveryRecord::getActualDeliveredQuantity)
                                        .sum();
                                double undeliveredAtStop = Math.max(0.0, oa.getAllocatedQuantity() - deliveredAtStop);
                                activeDispatchedAllocations += undeliveredAtStop;
                            }
                        }
                    }
                }
            }
        }
        return activeDispatchedAllocations;
    }

    private void releasePlanReservedStock(Long planId, SupplyItemType itemType, double quantityToRelease) {
        if (quantityToRelease <= 0.0) return;
        List<PlanDepotAllocation> depotAllocs = planDepotAllocationRepository.findByDeliveryPlanPlanId(planId);
        double remaining = quantityToRelease;

        for (PlanDepotAllocation pda : depotAllocs) {
            if (remaining <= 0.0) break;
            if (pda.getSupplyItemType() == itemType && pda.isReserved() && pda.getRemainingReservedQuantity() > 0.0) {
                double chunk = Math.min(remaining, pda.getRemainingReservedQuantity());
                depotInventoryService.releaseStock(pda.getDepot().getDepotId(), pda.getSupplyItemType(), chunk);
                pda.setReleasedQuantity(pda.getReleasedQuantity() + chunk);
                if (pda.getRemainingReservedQuantity() <= 0.0) {
                    pda.setReserved(false);
                }
                planDepotAllocationRepository.save(pda);
                remaining -= chunk;
            }
        }
    }

    private void releaseAllResidualPlanReservations(Long planId) {
        List<PlanDepotAllocation> depotAllocs = planDepotAllocationRepository.findByDeliveryPlanPlanId(planId);
        for (PlanDepotAllocation pda : depotAllocs) {
            if (pda.isReserved() && pda.getRemainingReservedQuantity() > 0.0) {
                double unconsumed = pda.getRemainingReservedQuantity();
                depotInventoryService.releaseStock(pda.getDepot().getDepotId(), pda.getSupplyItemType(), unconsumed);
                pda.setReleasedQuantity(pda.getReleasedQuantity() + unconsumed);
                pda.setReserved(false);
                planDepotAllocationRepository.save(pda);
                log.info("Released {} {} residual reserved stock from Depot #{} for Plan #{}",
                        unconsumed, pda.getSupplyItemType(), pda.getDepot().getDepotId(), planId);
            }
        }
    }

    private DeliveryMission requireMission(Long missionId) {
        if (missionId == null) {
            throw new IllegalArgumentException("Mission ID cannot be null");
        }
        return deliveryMissionRepository.findById(missionId)
                .orElseThrow(() -> new IllegalArgumentException("DeliveryMission not found with ID: " + missionId));
    }

    private DeliveryStop requireStop(Long stopId) {
        if (stopId == null) {
            throw new IllegalArgumentException("DeliveryStop ID cannot be null");
        }
        return deliveryStopRepository.findById(stopId)
                .orElseThrow(() -> new IllegalArgumentException("DeliveryStop not found with ID: " + stopId));
    }

    private DeliveryMissionResponseDTO toMissionDTO(DeliveryMission mission) {
        Long planId = mission.getPlanId();
        DeliveryPlan plan = mission.getDeliveryPlan();

        Long vehicleId = null;
        String vehicleReg = null;
        String vehicleType = null;
        if (plan != null && plan.getAssignedVehicle() != null) {
            DeliveryVehicle v = plan.getAssignedVehicle();
            vehicleId = v.getVehicleId();
            vehicleReg = v.getRegistrationNumber();
            vehicleType = v.getVehicleType() != null ? v.getVehicleType().name() : null;
        }

        List<DeliveryStop> stops = (planId != null)
                ? deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(planId)
                : List.of();

        int totalStops = stops.size();
        int deliveredStops = (int) stops.stream().filter(s -> s.getStatus() == DeliveryStopStatus.DELIVERED).count();
        int failedStops = (int) stops.stream().filter(s -> s.getStatus() == DeliveryStopStatus.FAILED).count();
        int pendingStops = (int) stops.stream().filter(s -> s.getStatus() == DeliveryStopStatus.PENDING || s.getStatus() == DeliveryStopStatus.ARRIVED).count();

        List<DeliveryRecord> records = (mission.getMissionId() != null)
                ? deliveryRecordRepository.findByDeliveryMissionMissionId(mission.getMissionId())
                : List.of();

        List<DeliveryStopResponseDTO> stopDTOs = stops.stream().map(this::toStopDTO).toList();

        return new DeliveryMissionResponseDTO(
                mission.getMissionId(),
                planId,
                mission.getDeliveryStatus() != null ? mission.getDeliveryStatus().name() : null,
                mission.getDispatchTime(),
                mission.getCompletionTime(),
                mission.getNotes(),
                vehicleId,
                vehicleReg,
                vehicleType,
                totalStops,
                deliveredStops,
                failedStops,
                pendingStops,
                records.size(),
                stopDTOs
        );
    }

    private DeliveryStopResponseDTO toStopDTO(DeliveryStop stop) {
        List<DeliveryStopAllocation> allocs = (stop.getStopId() != null)
                ? deliveryStopAllocationRepository.findByDeliveryStopStopId(stop.getStopId())
                : List.of();

        List<StopAllocationResponseDTO> allocDTOs = allocs.stream()
                .map(a -> new StopAllocationResponseDTO(
                        a.getAllocationId(),
                        a.getRequestId(),
                        a.getSupplyItemType(),
                        a.getAllocatedQuantity(),
                        a.getUnit()
                ))
                .toList();

        List<DeliveryRecord> records = (stop.getStopId() != null)
                ? deliveryRecordRepository.findByDeliveryStopStopId(stop.getStopId())
                : List.of();

        List<DeliveryRecordResponseDTO> recordDTOs = records.stream().map(this::toRecordDTO).toList();

        DeliveryStopResponseDTO dto = new DeliveryStopResponseDTO(
                stop.getStopId(),
                stop.getStopSequence(),
                stop.getZone() != null ? stop.getZone().getZoneId() : null,
                stop.getZone() != null ? stop.getZone().getZoneName() : null,
                stop.getStatus(),
                stop.getNotes(),
                allocDTOs
        );
        dto.setPlanId(stop.getDeliveryPlan() != null ? stop.getDeliveryPlan().getPlanId() : null);
        dto.setActualArrivalTime(stop.getActualArrivalTime());
        dto.setRecords(recordDTOs);
        return dto;
    }

    private DeliveryRecordResponseDTO toRecordDTO(DeliveryRecord record) {
        return new DeliveryRecordResponseDTO(
                record.getDeliveryRecordId(),
                record.getMissionId(),
                record.getStopId(),
                record.getRequestId(),
                record.getSupplyItemType(),
                record.getPlannedQuantity(),
                record.getActualDeliveredQuantity(),
                record.getDeliveryTimestamp(),
                record.getRecordedBy(),
                record.getNotes(),
                record.isFullyDelivered(),
                record.getUndeliveredQuantity()
        );
    }

    private static final Map<String, int[]> MAP_NODE_COORDS = Map.of(
            "DEPOT_1", new int[]{90, 240},
            "DEPOT_2", new int[]{890, 420},
            "ZONE_1", new int[]{270, 200},
            "ZONE_2", new int[]{570, 160},
            "ZONE_3", new int[]{270, 420},
            "ZONE_4", new int[]{630, 420},
            "HQ_STAGING", new int[]{100, 80}
    );

    @Override
    @Transactional(readOnly = true)
    public List<ActiveSupplyMissionMapDTO> getActiveSupplyMissionsForMap() {
        List<DeliveryMission> activeMissions = deliveryMissionRepository.findByDeliveryStatusIn(
                List.of(DeliveryStatus.DISPATCHED, DeliveryStatus.IN_TRANSIT)
        );

        List<ActiveSupplyMissionMapDTO> result = new ArrayList<>();
        int missionIndex = 0;

        for (DeliveryMission mission : activeMissions) {
            DeliveryPlan plan = mission.getDeliveryPlan();
            if (plan == null) continue;

            ActiveSupplyMissionMapDTO dto = new ActiveSupplyMissionMapDTO();
            dto.setMissionId(mission.getMissionId());
            dto.setPlanId(plan.getPlanId());
            dto.setDeliveryStatus(mission.getDeliveryStatus().name());
            dto.setDispatchTime(mission.getDispatchTime());
            dto.setNotes(mission.getNotes());

            // Vehicle Details
            DeliveryVehicle vehicle = plan.getAssignedVehicle();
            if (vehicle != null) {
                dto.setAssignedVehicleRegistration(vehicle.getRegistrationNumber());
                dto.setAssignedVehicleName(vehicle.getName());
                dto.setAssignedVehicleType(vehicle.getVehicleType() != null ? vehicle.getVehicleType().name() : null);
            } else {
                dto.setAssignedVehicleRegistration("UNASSIGNED");
                dto.setAssignedVehicleName("Unassigned Fleet Vehicle");
            }

            // Sourced Depots (Source Depot and any secondary Multi-Depot pickup locations)
            Depot sourceDepot = plan.getSourceDepot();
            List<PlanDepotAllocation> depotAllocs = plan.getPlanId() != null
                    ? planDepotAllocationRepository.findByDeliveryPlanPlanId(plan.getPlanId())
                    : (plan.getDepotAllocations() != null ? plan.getDepotAllocations() : List.of());

            List<Depot> uniqueDepots = new ArrayList<>();
            if (sourceDepot != null) {
                uniqueDepots.add(sourceDepot);
            }
            for (PlanDepotAllocation pda : depotAllocs) {
                if (pda.getDepot() != null && uniqueDepots.stream().noneMatch(d -> Objects.equals(d.getDepotId(), pda.getDepot().getDepotId()))) {
                    uniqueDepots.add(pda.getDepot());
                }
            }
            Map<String, String> depotNameToZone = new HashMap<>();
            if (uniqueDepots.isEmpty() && sourceDepot == null) {
                dto.getStartDepotNames().add("Depot 1");
                dto.getStartDepotNodeKeys().add("DEPOT_1");
                depotNameToZone.put("DEPOT 1", "Zone A");
            } else {
                for (Depot d : uniqueDepots) {
                    dto.getStartDepotNames().add(d.getDepotName());
                    dto.getStartDepotNodeKeys().add(normalizeToMapNode(d.getDepotName(), d.getZone() != null ? d.getZone().getZoneId() : null));
                    if (d.getDepotName() != null) {
                        String zName = d.getZone() != null ? d.getZone().getZoneName() : "Zone A";
                        depotNameToZone.put(d.getDepotName().trim().toUpperCase(), zName);
                    }
                }
            }

            // Stops and Relief Item Allocations
            List<DeliveryStop> stops = plan.getPlanId() != null
                    ? deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(plan.getPlanId())
                    : (plan.getStops() != null ? plan.getStops() : List.of());

            dto.setTotalStops(stops.size());
            int deliveredCount = 0;
            int failedCount = 0;
            int pendingCount = 0;
            Integer currentStopSeq = null;

            List<ActiveSupplyStopMapDTO> stopDTOs = new ArrayList<>();
            for (DeliveryStop stop : stops) {
                if (stop.getStatus() == DeliveryStopStatus.DELIVERED) {
                    deliveredCount++;
                } else if (stop.getStatus() == DeliveryStopStatus.FAILED) {
                    failedCount++;
                } else {
                    pendingCount++;
                    if (currentStopSeq == null) {
                        currentStopSeq = stop.getStopSequence();
                    }
                }

                List<DeliveryStopAllocation> allocs = stop.getStopId() != null
                        ? deliveryStopAllocationRepository.findByDeliveryStopStopId(stop.getStopId())
                        : (stop.getAllocations() != null ? stop.getAllocations() : List.of());

                double foodQty = 0.0;
                double waterQty = 0.0;
                double medicalQty = 0.0;
                List<ActiveSupplyAllocationDTO> allocList = new ArrayList<>();

                for (DeliveryStopAllocation alloc : allocs) {
                    if (alloc.getSupplyItemType() == SupplyItemType.FOOD_RATIONS) {
                        foodQty += alloc.getAllocatedQuantity();
                    } else if (alloc.getSupplyItemType() == SupplyItemType.POTABLE_WATER) {
                        waterQty += alloc.getAllocatedQuantity();
                    } else if (alloc.getSupplyItemType() == SupplyItemType.MEDICAL_KIT) {
                        medicalQty += alloc.getAllocatedQuantity();
                    }
                    allocList.add(new ActiveSupplyAllocationDTO(
                            alloc.getAllocationId(),
                            alloc.getRequestId(),
                            alloc.getSupplyItemType() != null ? alloc.getSupplyItemType().name() : null,
                            alloc.getAllocatedQuantity(),
                            alloc.getUnit()
                    ));
                }

                List<String> summaryParts = new ArrayList<>();
                if (foodQty > 0) summaryParts.add(String.format("%.0f pkts food", foodQty));
                if (waterQty > 0) summaryParts.add(String.format("%.0f L water", waterQty));
                if (medicalQty > 0) summaryParts.add(String.format("%.0f kits med", medicalQty));
                String allocSummary = summaryParts.isEmpty() ? "No stock allocated" : String.join(", ", summaryParts);

                String zoneName = stop.getZone() != null ? stop.getZone().getZoneName() : "Zone (Unspecified)";
                Integer zoneId = stop.getZone() != null ? stop.getZone().getZoneId() : null;
                String zoneNodeKey = normalizeToMapNode(zoneName, zoneId);

                stopDTOs.add(new ActiveSupplyStopMapDTO(
                        stop.getStopId(),
                        stop.getStopSequence(),
                        zoneId,
                        zoneName,
                        zoneNodeKey,
                        stop.getStatus() != null ? stop.getStatus().name() : "PENDING",
                        foodQty,
                        waterQty,
                        medicalQty,
                        allocSummary,
                        allocList
                ));
            }

            dto.setDeliveredStops(deliveredCount);
            dto.setFailedStops(failedCount);
            dto.setPendingStops(pendingCount);
            dto.setCurrentStopSequence(currentStopSeq != null ? currentStopSeq : (stops.isEmpty() ? null : stops.get(stops.size() - 1).getStopSequence()));
            dto.setStops(stopDTOs);

            // Compute overland road network routing waypoints
            List<String> routeNodeNames = new ArrayList<>();
            for (String depotName : dto.getStartDepotNames()) {
                if (!routeNodeNames.contains(depotName)) {
                    routeNodeNames.add(depotName);
                }
            }
            for (ActiveSupplyStopMapDTO sDto : stopDTOs) {
                routeNodeNames.add(sDto.getZoneName());
            }

            List<String> waypoints = new ArrayList<>();
            double totalDist = 0.0;
            double totalTime = 0.0;

            if (routeNodeNames.size() >= 2) {
                for (int i = 0; i < routeNodeNames.size() - 1; i++) {
                    String fromLoc = routeNodeNames.get(i);
                    String toLoc = routeNodeNames.get(i + 1);

                    String fromZone = resolveConnectedZone(fromLoc, depotNameToZone);
                    String toZone = resolveConnectedZone(toLoc, depotNameToZone);

                    roadNetworkService.registerLocationIfAbsent(fromLoc, fromZone);
                    roadNetworkService.registerLocationIfAbsent(toLoc, toZone);

                    RoadNetworkService.PathResult path = roadNetworkService.findShortestPath(fromLoc, toLoc);
                    if (path.reachable() && !path.nodeSequence().isEmpty()) {
                        totalDist += path.totalDistanceKm();
                        totalTime += path.totalTravelTimeMinutes();
                        for (String node : path.nodeSequence()) {
                            String mapKey = normalizeToMapNode(node, null);
                            if (waypoints.isEmpty() || !waypoints.get(waypoints.size() - 1).equals(mapKey)) {
                                waypoints.add(mapKey);
                            }
                        }
                    } else {
                        String fromKey = normalizeToMapNode(fromLoc, null);
                        String toKey = normalizeToMapNode(toLoc, null);
                        if (waypoints.isEmpty() || !waypoints.get(waypoints.size() - 1).equals(fromKey)) {
                            waypoints.add(fromKey);
                        }
                        if (waypoints.isEmpty() || !waypoints.get(waypoints.size() - 1).equals(toKey)) {
                            waypoints.add(toKey);
                        }
                    }
                }
            } else if (routeNodeNames.size() == 1) {
                waypoints.add(normalizeToMapNode(routeNodeNames.get(0), null));
            }

            if (waypoints.size() < 2) {
                String startKey = dto.getStartDepotNodeKeys().isEmpty() ? "DEPOT_1" : dto.getStartDepotNodeKeys().get(0);
                if (waypoints.isEmpty()) {
                    waypoints.add(startKey);
                }
                for (ActiveSupplyStopMapDTO sDto : stopDTOs) {
                    if (sDto.getZoneNodeKey() != null && !waypoints.contains(sDto.getZoneNodeKey())) {
                        waypoints.add(sDto.getZoneNodeKey());
                    }
                }
            }

            dto.setWaypoints(waypoints);
            dto.setTotalDistanceKm(Math.round(totalDist * 10.0) / 10.0);
            dto.setTotalTravelTimeMinutes(Math.round(totalTime * 10.0) / 10.0);

            // Route summary
            List<String> summaryNames = new ArrayList<>();
            for (String dName : dto.getStartDepotNames()) {
                if (!summaryNames.contains(dName)) summaryNames.add(dName);
            }
            for (ActiveSupplyStopMapDTO sDto : stopDTOs) {
                summaryNames.add(sDto.getZoneName());
            }
            dto.setRouteSummary(String.join(" → ", summaryNames));

            // Geometric marker position
            SupplyMapMarkerPositionDTO markerPos = computeSupplyMarkerPosition(
                    mission, plan, dto, missionIndex++
            );
            dto.setMarkerPosition(markerPos);

            result.add(dto);
        }

        return result;
    }

    private SupplyMapMarkerPositionDTO computeSupplyMarkerPosition(
            DeliveryMission mission, DeliveryPlan plan, ActiveSupplyMissionMapDTO dto, int missionIndex) {

        String startDepotKey = dto.getStartDepotNodeKeys().isEmpty() ? "DEPOT_1" : dto.getStartDepotNodeKeys().get(0);
        int[] startCoords = MAP_NODE_COORDS.getOrDefault(startDepotKey, new int[]{90, 240});

        double jitterX = ((missionIndex % 3) - 1) * 12.0;
        double jitterY = (((missionIndex / 3) % 3) - 1) * 12.0;

        if (mission.getDeliveryStatus() == DeliveryStatus.DISPATCHED) {
            if (!dto.getStops().isEmpty()) {
                String firstStopKey = dto.getStops().get(0).getZoneNodeKey();
                int[] firstStopCoords = MAP_NODE_COORDS.getOrDefault(firstStopKey, startCoords);
                double x = startCoords[0] + 0.22 * (firstStopCoords[0] - startCoords[0]) + jitterX;
                double y = startCoords[1] + 0.22 * (firstStopCoords[1] - startCoords[1]) + jitterY;
                String vehicleReg = dto.getAssignedVehicleRegistration() != null ? dto.getAssignedVehicleRegistration() : "Vehicle";
                return new SupplyMapMarkerPositionDTO(x, y, "DISPATCHED", "Dispatched from " + (dto.getStartDepotNames().isEmpty() ? "Depot" : dto.getStartDepotNames().get(0)),
                        vehicleReg + " departed depot; initiating delivery run");
            } else {
                return new SupplyMapMarkerPositionDTO(startCoords[0] + 15 + jitterX, startCoords[1] - 15 + jitterY,
                        "DISPATCHED", "Dispatched", "Vehicle dispatched from depot staging area");
            }
        }

        List<ActiveSupplyStopMapDTO> stops = dto.getStops();
        ActiveSupplyStopMapDTO currentStop = null;
        ActiveSupplyStopMapDTO prevStop = null;

        for (int i = 0; i < stops.size(); i++) {
            ActiveSupplyStopMapDTO s = stops.get(i);
            if ("ARRIVED".equalsIgnoreCase(s.getStatus()) || "PENDING".equalsIgnoreCase(s.getStatus())) {
                currentStop = s;
                prevStop = (i > 0) ? stops.get(i - 1) : null;
                break;
            }
        }

        if (currentStop != null) {
            int[] currentStopCoords = MAP_NODE_COORDS.getOrDefault(currentStop.getZoneNodeKey(), startCoords);
            String vehicleReg = dto.getAssignedVehicleRegistration() != null ? dto.getAssignedVehicleRegistration() : "Vehicle";

            if ("ARRIVED".equalsIgnoreCase(currentStop.getStatus())) {
                double x = currentStopCoords[0] + jitterX;
                double y = currentStopCoords[1] + 28 + jitterY;
                return new SupplyMapMarkerPositionDTO(x, y, "ARRIVED", "Arrived at " + currentStop.getZoneName(),
                        vehicleReg + " arrived at Stop " + currentStop.getStopSequence() + " (" + currentStop.getZoneName() + "); relief distribution active");
            } else {
                int[] originCoords = (prevStop != null)
                        ? MAP_NODE_COORDS.getOrDefault(prevStop.getZoneNodeKey(), startCoords)
                        : startCoords;
                double x = originCoords[0] + 0.50 * (currentStopCoords[0] - originCoords[0]) + jitterX;
                double y = originCoords[1] + 0.50 * (currentStopCoords[1] - originCoords[1]) + jitterY;
                return new SupplyMapMarkerPositionDTO(x, y, "IN_TRANSIT", "En route to " + currentStop.getZoneName(),
                        vehicleReg + " in transit to Stop " + currentStop.getStopSequence() + " (" + currentStop.getZoneName() + ")");
            }
        }

        if (!stops.isEmpty()) {
            ActiveSupplyStopMapDTO last = stops.get(stops.size() - 1);
            int[] lastCoords = MAP_NODE_COORDS.getOrDefault(last.getZoneNodeKey(), startCoords);
            return new SupplyMapMarkerPositionDTO(lastCoords[0] + jitterX, lastCoords[1] + 28 + jitterY,
                    "FINAL_STOP", "All Stops Serviced", "Final delivery stop completed; awaiting mission closure");
        }

        return new SupplyMapMarkerPositionDTO(startCoords[0] + jitterX, startCoords[1] + jitterY,
                "ACTIVE", "Active Mission", "Mission in progress");
    }

    private String resolveConnectedZone(String locationName, Map<String, String> depotNameToZone) {
        if (locationName == null) return "Zone A";
        String trimmed = locationName.trim();
        String upper = trimmed.toUpperCase();
        if (depotNameToZone != null && depotNameToZone.containsKey(upper)) {
            return depotNameToZone.get(upper);
        }
        if (upper.contains("DEPOT 2") || upper.contains("DEPOT_2") || upper.equals("D2") || upper.contains("FORWARD DEPOT 2")) {
            return "Zone D";
        }
        if (upper.contains("DEPOT 1") || upper.contains("DEPOT_1") || upper.equals("D1") || upper.contains("LOGISTICS DEPOT 1") || upper.contains("CENTRAL")) {
            return "Zone A";
        }
        if (upper.contains("ZONE D") || upper.contains("ZONE 4") || upper.contains("ZONE_4") || upper.contains("HIGHLAND") || upper.contains("LOWLAND")) {
            return "Zone D";
        }
        if (upper.contains("ZONE C") || upper.contains("ZONE 3") || upper.contains("ZONE_3") || upper.contains("COASTAL") || upper.contains("PLAIN")) {
            return "Zone C";
        }
        if (upper.contains("ZONE B") || upper.contains("ZONE 2") || upper.contains("ZONE_2") || upper.contains("DOWNTOWN") || upper.contains("LEVEE")) {
            return "Zone B";
        }
        if (upper.contains("ZONE A") || upper.contains("ZONE 1") || upper.contains("ZONE_1") || upper.contains("RIVERBANK") || upper.contains("BASIN")) {
            return "Zone A";
        }
        return trimmed;
    }

    private String normalizeToMapNode(String locationName, Integer zoneId) {
        if (locationName == null && zoneId != null) {
            return "ZONE_" + zoneId;
        }
        if (locationName == null) return "ZONE_1";
        String loc = locationName.trim().toUpperCase();
        if (loc.contains("DEPOT 1") || loc.contains("DEPOT_1") || loc.equals("D1") || loc.contains("LOGISTICS DEPOT 1") || loc.contains("CENTRAL")) {
            return "DEPOT_1";
        }
        if (loc.contains("DEPOT 2") || loc.contains("DEPOT_2") || loc.equals("D2") || loc.contains("FORWARD DEPOT 2")) {
            return "DEPOT_2";
        }
        if (loc.equals("ZONE A") || loc.equals("ZONE 1") || loc.equals("ZONE_1") || loc.contains("ZONE A") || (zoneId != null && zoneId == 1)) {
            return "ZONE_1";
        }
        if (loc.equals("ZONE B") || loc.equals("ZONE 2") || loc.equals("ZONE_2") || loc.contains("ZONE B") || (zoneId != null && zoneId == 2)) {
            return "ZONE_2";
        }
        if (loc.equals("ZONE C") || loc.equals("ZONE 3") || loc.equals("ZONE_3") || loc.contains("ZONE C") || (zoneId != null && zoneId == 3)) {
            return "ZONE_3";
        }
        if (loc.equals("ZONE D") || loc.equals("ZONE 4") || loc.equals("ZONE_4") || loc.contains("ZONE D") || (zoneId != null && zoneId == 4)) {
            return "ZONE_4";
        }
        if (zoneId != null) {
            return "ZONE_" + zoneId;
        }
        return loc;
    }
}

package com.floodrescue.supply.service.impl;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.supply.domain.enums.DeliveryStopStatus;
import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryStop;
import com.floodrescue.supply.domain.model.DeliveryStopAllocation;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.domain.model.PlanDepotAllocation;
import com.floodrescue.supply.dto.CreateDeliveryPlanRequestDTO;
import com.floodrescue.supply.dto.DeliveryPlanResponseDTO;
import com.floodrescue.supply.dto.DeliveryStopResponseDTO;
import com.floodrescue.supply.dto.DepotStockAllocationDTO;
import com.floodrescue.supply.dto.MultiDepotSourcingResultDTO;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.model.DeliveryAuditLog;
import com.floodrescue.supply.domain.value.CargoLoad;
import com.floodrescue.supply.dto.DeliveryAuditLogResponseDTO;
import com.floodrescue.supply.dto.DeliveryPlanCandidateDTO;
import com.floodrescue.supply.dto.ManualDeliveryStopDTO;
import com.floodrescue.supply.dto.ManualStopAllocationDTO;
import com.floodrescue.supply.dto.OptimizedRouteDTO;
import com.floodrescue.supply.dto.PlanDepotAllocationResponseDTO;
import com.floodrescue.supply.dto.PlanValidationResultDTO;
import com.floodrescue.supply.dto.RejectAndCreatePlanRequestDTO;
import com.floodrescue.supply.dto.StopAllocationResponseDTO;
import com.floodrescue.supply.gateway.SupplyRequestGateway;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.repository.DeliveryAuditLogRepository;
import com.floodrescue.supply.repository.DeliveryPlanRepository;
import com.floodrescue.supply.repository.DeliveryStopRepository;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import com.floodrescue.supply.repository.DepotInventoryRepository;
import com.floodrescue.supply.repository.DepotRepository;
import com.floodrescue.supply.service.CargoSuitabilityService;
import com.floodrescue.supply.service.DeliveryCandidateRoutingService;
import com.floodrescue.supply.service.DeliveryPlanningService;
import com.floodrescue.supply.service.MultiDepotSourcingService;
import com.floodrescue.supply.service.RoadNetworkService;
import com.floodrescue.supply.service.RouteOptimizationService;
import com.floodrescue.supply.service.SupplyRequestIntakeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementation of DeliveryPlanningService.
 * Coordinates multi-zone grouping, request-stop allocations, multi-depot sourcing estimation,
 * strict plan validation, and atomic approval with stock reservation.
 */
@Service
@Transactional(readOnly = true)
public class DeliveryPlanningServiceImpl implements DeliveryPlanningService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryPlanningServiceImpl.class);

    private final DeliveryPlanRepository deliveryPlanRepository;
    private final DeliveryStopRepository deliveryStopRepository;
    private final DepotRepository depotRepository;
    private final DepotInventoryRepository depotInventoryRepository;
    private final SupplyRequestGateway supplyRequestGateway;
    private final SupplyRequestIntakeService supplyRequestIntakeService;
    private final MultiDepotSourcingService multiDepotSourcingService;
    private final DeliveryVehicleRepository deliveryVehicleRepository;
    private final RouteOptimizationService routeOptimizationService;
    private final DeliveryCandidateRoutingService deliveryCandidateRoutingService;
    private final DeliveryAuditLogRepository deliveryAuditLogRepository;
    private final CargoSuitabilityService cargoSuitabilityService;
    private final ZoneRepository zoneRepository;
    private final RoadNetworkService roadNetworkService;

    public DeliveryPlanningServiceImpl(DeliveryPlanRepository deliveryPlanRepository,
                                       DeliveryStopRepository deliveryStopRepository,
                                       DepotRepository depotRepository,
                                       DepotInventoryRepository depotInventoryRepository,
                                       SupplyRequestGateway supplyRequestGateway,
                                       SupplyRequestIntakeService supplyRequestIntakeService,
                                       MultiDepotSourcingService multiDepotSourcingService,
                                       DeliveryVehicleRepository deliveryVehicleRepository,
                                       RouteOptimizationService routeOptimizationService,
                                       DeliveryCandidateRoutingService deliveryCandidateRoutingService,
                                       DeliveryAuditLogRepository deliveryAuditLogRepository,
                                       CargoSuitabilityService cargoSuitabilityService,
                                       ZoneRepository zoneRepository,
                                       RoadNetworkService roadNetworkService) {
        this.deliveryPlanRepository = deliveryPlanRepository;
        this.deliveryStopRepository = deliveryStopRepository;
        this.depotRepository = depotRepository;
        this.depotInventoryRepository = depotInventoryRepository;
        this.supplyRequestGateway = supplyRequestGateway;
        this.supplyRequestIntakeService = supplyRequestIntakeService;
        this.multiDepotSourcingService = multiDepotSourcingService;
        this.deliveryVehicleRepository = deliveryVehicleRepository;
        this.routeOptimizationService = routeOptimizationService;
        this.deliveryCandidateRoutingService = deliveryCandidateRoutingService;
        this.deliveryAuditLogRepository = deliveryAuditLogRepository;
        this.cargoSuitabilityService = cargoSuitabilityService;
        this.zoneRepository = zoneRepository;
        this.roadNetworkService = roadNetworkService;
    }

    @Override
    @Transactional
    public DeliveryPlanResponseDTO createDraftDeliveryPlan(CreateDeliveryPlanRequestDTO request) {
        List<DeliveryPlanResponseDTO> plans = createDraftDeliveryPlans(request);
        return plans.get(0);
    }

    @Override
    @Transactional
    public List<DeliveryPlanResponseDTO> createDraftDeliveryPlans(CreateDeliveryPlanRequestDTO request) {
        if (request == null || request.getRequestIds() == null || request.getRequestIds().isEmpty()) {
            throw new IllegalArgumentException("Cannot create delivery plan: At least one request ID must be provided");
        }

        List<Long> distinctIds = request.getRequestIds().stream().distinct().toList();
        log.info("Creating candidate-optimized delivery plan for {} distinct requests", distinctIds.size());

        // 1. Validate and fetch each canonical request
        List<EmergencyRequest> validRequests = new ArrayList<>();
        for (Long reqId : distinctIds) {
            if (reqId == null) {
                throw new IllegalArgumentException("Request ID cannot be null");
            }
            EmergencyRequest req = supplyRequestGateway.getRequestById(reqId)
                    .orElseThrow(() -> new IllegalArgumentException("Canonical emergency request not found with ID: " + reqId));

            if (!supplyRequestGateway.isEligibleSupplyRequest(req)) {
                throw new IllegalArgumentException("Request #" + reqId + " is not an eligible supply request (Type: "
                        + req.getRequestType() + ", Status: " + req.getStatus() + ")");
            }

            double remainingDemand = supplyRequestIntakeService.getRemainingDemand(reqId);
            if (remainingDemand <= 0.0) {
                throw new IllegalArgumentException("Request #" + reqId + " has no remaining allocatable demand (already delivered or reserved under approved plans)");
            }

            validRequests.add(req);
        }

        // 2. Evaluate Candidate Strategies (Single Depot, Split Missions, Multi-Pickup Tour)
        var evalResult = deliveryCandidateRoutingService.evaluateCandidates(validRequests, request.getStartDepotId());
        var bestBp = evalResult.bestBlueprint();
        String selectionReason = evalResult.selectionReason();

        List<DeliveryPlan> createdPlans = new ArrayList<>();

        if (bestBp.splitMissionBlueprints() != null && !bestBp.splitMissionBlueprints().isEmpty()) {
            // Candidate B: Split into separate missions per depot
            String splitGroupId = "SPLIT-" + System.currentTimeMillis();
            int missionIdx = 1;
            int totalMissions = bestBp.splitMissionBlueprints().size();

            for (var subBp : bestBp.splitMissionBlueprints()) {
                DeliveryPlan plan = buildPlanFromBlueprint(subBp, request.getNotes(), selectionReason);
                plan.setSplitGroupId(splitGroupId);
                plan.setNotes(String.format("Split mission %d of %d (%s) | %s",
                        missionIdx++, totalMissions, subBp.sourceDepot().getDepotName(),
                        request.getNotes() != null ? request.getNotes().trim() : "Multi-depot split plan"));
                DeliveryPlan saved = deliveryPlanRepository.save(plan);
                createdPlans.add(saved);
            }
        } else {
            // Single Plan (Candidate A or Candidate C)
            DeliveryPlan plan = buildPlanFromBlueprint(bestBp, request.getNotes(), selectionReason);
            DeliveryPlan saved = deliveryPlanRepository.save(plan);
            createdPlans.add(saved);
        }

        List<DeliveryPlanResponseDTO> dtos = createdPlans.stream()
                .map(this::mapToPlanDTO)
                .toList();

        // Cross-link split plans and attach candidate evaluation metadata to response DTOs
        for (DeliveryPlanResponseDTO dto : dtos) {
            dto.setSplitPlans(dtos);
            dto.setSelectionReason(selectionReason);
            dto.setCandidateEvaluations(evalResult.allCandidates());
        }

        log.info("Created {} delivery plan(s) via strategy '{}' with reason: {}",
                dtos.size(), bestBp.candidateDTO().getCandidateType(), selectionReason);

        return dtos;
    }

    private DeliveryPlan buildPlanFromBlueprint(
            DeliveryCandidateRoutingService.CandidatePlanBlueprint bp,
            String operatorNotes,
            String selectionReason) {

        DeliveryPlan plan = new DeliveryPlan();
        plan.setApprovalStatus(PlanApprovalStatus.DRAFT);
        plan.setSourceDepot(bp.sourceDepot());
        plan.setRouteSummary(bp.candidateDTO().getRouteSummary());
        plan.setEstimatedTotalDistanceKm(bp.candidateDTO().getTotalDistanceKm());
        plan.setEstimatedTravelTimeMinutes(bp.candidateDTO().getTotalTravelTimeMinutes());
        plan.setNotes(operatorNotes != null ? operatorNotes.trim() : "Draft Multi-Zone Supply Delivery Plan");
        plan.setSelectionReason(selectionReason);

        // Add Stops and Allocations
        for (var stopDef : bp.stops()) {
            DeliveryStop stop = new DeliveryStop(
                    plan,
                    stopDef.stopSequence(),
                    stopDef.zone(),
                    DeliveryStopStatus.PENDING,
                    null,
                    "Stop for " + stopDef.zone().getZoneName()
            );
            plan.addStop(stop);

            for (var allocDef : stopDef.allocations()) {
                DeliveryStopAllocation alloc = new DeliveryStopAllocation(
                        stop,
                        allocDef.requestId(),
                        allocDef.itemType(),
                        allocDef.demandQuantity(),
                        allocDef.allocatedQuantity(),
                        allocDef.unit(),
                        "Planned relief delivery"
                );
                stop.addAllocation(alloc);
            }
        }

        // Add Depot Allocations
        for (Map.Entry<String, Double> entry : bp.depotAllocations().entrySet()) {
            String[] parts = entry.getKey().split(":");
            Long dId = Long.parseLong(parts[0]);
            SupplyItemType it = SupplyItemType.valueOf(parts[1]);
            Depot depot = depotRepository.findById(dId)
                    .orElseThrow(() -> new IllegalStateException("Depot not found with ID: " + dId));

            PlanDepotAllocation pda = new PlanDepotAllocation(
                    plan,
                    depot,
                    it,
                    entry.getValue(),
                    it.getDefaultUnit()
            );
            plan.addDepotAllocation(pda);
        }

        return plan;
    }

    @Override
    public List<DeliveryPlanResponseDTO> getAllDeliveryPlans() {
        return deliveryPlanRepository.findAll().stream()
                .map(this::mapToPlanDTO)
                .toList();
    }

    @Override
    public Optional<DeliveryPlanResponseDTO> getDeliveryPlanById(Long planId) {
        if (planId == null) return Optional.empty();
        return deliveryPlanRepository.findById(planId).map(this::mapToPlanDTO);
    }

    @Override
    public PlanValidationResultDTO validateDeliveryPlan(Long planId) {
        if (planId == null) {
            return PlanValidationResultDTO.failed(List.of("Plan ID cannot be null"), List.of());
        }

        Optional<DeliveryPlan> opt = deliveryPlanRepository.findById(planId);
        if (opt.isEmpty()) {
            return PlanValidationResultDTO.failed(List.of("Delivery plan not found with ID: " + planId), List.of());
        }

        DeliveryPlan plan = opt.get();
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        // 1. Verify Stop existence
        if (plan.getStops().isEmpty()) {
            errors.add("Delivery plan must contain at least one delivery stop.");
        }

        // 2. Verify Stop sequence order and Zone validity
        Set<Integer> sequences = new HashSet<>();
        for (int i = 0; i < plan.getStops().size(); i++) {
            DeliveryStop stop = plan.getStops().get(i);
            if (stop.getZone() == null || stop.getZone().getZoneId() == null) {
                errors.add("Delivery stop #" + (i + 1) + " must reference a valid canonical Zone.");
            }
            if (stop.getStopSequence() <= 0) {
                errors.add("Delivery stop sequence must be positive: " + stop.getStopSequence());
            }
            if (!sequences.add(stop.getStopSequence())) {
                errors.add("Duplicate stop sequence number detected: " + stop.getStopSequence());
            }

            // 3. Verify Request Allocations at this stop
            if (stop.getAllocations().isEmpty()) {
                warnings.add("Delivery stop #" + stop.getStopSequence() + " (" +
                        (stop.getZone() != null ? stop.getZone().getZoneName() : "unknown") + ") has no assigned request allocations.");
            }

            for (DeliveryStopAllocation alloc : stop.getAllocations()) {
                if (alloc.getPlannedQuantity() <= 0.0) {
                    errors.add("Planned allocation quantity for Request #" + alloc.getRequestId() + " must be positive.");
                }

                // Check canonical request
                Optional<EmergencyRequest> reqOpt = supplyRequestGateway.getRequestById(alloc.getRequestId());
                if (reqOpt.isEmpty()) {
                    errors.add("Planned canonical EmergencyRequest #" + alloc.getRequestId() + " does not exist.");
                } else {
                    EmergencyRequest req = reqOpt.get();
                    if (req.getStatus() == RequestStatus.REJECTED || req.getStatus() == RequestStatus.RESOLVED) {
                        errors.add("Request #" + alloc.getRequestId() + " is in terminal status: " + req.getStatus());
                    }

                    if (stop.getZone() != null && req.getZone() != null &&
                            !stop.getZone().getZoneId().equals(req.getZone().getZoneId())) {
                        errors.add("Request #" + alloc.getRequestId() + " belongs to " + req.getZone().getZoneName()
                                + " but is allocated to a stop in " + stop.getZone().getZoneName());
                    }

                    double remainingDemand = supplyRequestIntakeService.getRemainingDemand(alloc.getRequestId(), plan.getPlanId());
                    if (alloc.getPlannedQuantity() > remainingDemand + 0.001) {
                        errors.add("Planned quantity (" + alloc.getPlannedQuantity() + ") exceeds remaining demand ("
                                + remainingDemand + ") for Request #" + alloc.getRequestId());
                    }
                }

                if (alloc.isHasShortage()) {
                    warnings.add("Request #" + alloc.getRequestId() + " has an unallocated shortage of "
                            + alloc.getShortageQuantity() + " " + alloc.getUnit());
                }
            }
        }

        // 4. Verify Depot Stock Availability
        for (PlanDepotAllocation pda : plan.getDepotAllocations()) {
            if (pda.getDepot() == null || !pda.getDepot().isActive()) {
                errors.add("Depot allocation references an inactive or missing depot: " +
                        (pda.getDepot() != null ? pda.getDepot().getDepotName() : "null"));
            } else {
                Optional<DepotInventory> invOpt = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                        pda.getDepot().getDepotId(), pda.getSupplyItemType());

                if (invOpt.isEmpty() || invOpt.get().getAvailableQuantity() < pda.getAllocatedQuantity()) {
                    double avail = invOpt.map(DepotInventory::getAvailableQuantity).orElse(0.0);
                    errors.add(String.format("Insufficient stock at %s for %s. Required: %.1f, Available: %.1f",
                            pda.getDepot().getDepotName(), pda.getSupplyItemType(), pda.getAllocatedQuantity(), avail));
                }
            }
        }

        boolean isValid = errors.isEmpty();
        return new PlanValidationResultDTO(isValid, errors, warnings);
    }

    @Override
    @Transactional
    public DeliveryPlanResponseDTO approveDeliveryPlan(Long planId, String officerName) {
        if (planId == null) {
            throw new IllegalArgumentException("Plan ID cannot be null");
        }

        DeliveryPlan plan = deliveryPlanRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery plan not found with ID: " + planId));

        if (plan.getApprovalStatus() != PlanApprovalStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT delivery plans can be approved. Current status: " + plan.getApprovalStatus());
        }

        // 1. Execute strict validation before approval
        PlanValidationResultDTO validation = validateDeliveryPlan(planId);
        if (!validation.isValid()) {
            throw new IllegalStateException("Delivery plan #" + planId + " failed validation: " +
                    String.join("; ", validation.getErrors()));
        }

        // 1b. Re-check vehicle availability at approval time if a vehicle was assigned (prevent double-booking)
        if (plan.getAssignedVehicle() != null) {
            DeliveryVehicle assigned = plan.getAssignedVehicle();
            if (!assigned.isActive() || !assigned.isAvailable()) {
                throw new IllegalStateException("Cannot approve delivery plan #" + planId +
                        ": Assigned vehicle " + assigned.getRegistrationNumber() + " is no longer available in the fleet.");
            }
        }

        // 2. Commit two-phase atomic stock reservations across source depots
        List<DepotStockAllocationDTO> toReserve = plan.getDepotAllocations().stream()
                .map(pda -> new DepotStockAllocationDTO(
                        pda.getDepot().getDepotId(),
                        pda.getDepot().getDepotName(),
                        pda.getSupplyItemType(),
                        pda.getAllocatedQuantity(),
                        pda.getUnit()
                ))
                .toList();

        if (!toReserve.isEmpty()) {
            multiDepotSourcingService.reserveSourcingAllocation(toReserve);
            plan.getDepotAllocations().forEach(pda -> pda.setReserved(true));
        }

        // 3. Mark delivery plan approved
        plan.approve(officerName);

        // 4. Record informational audit events for each planned request WITHOUT altering canonical status
        for (DeliveryStop stop : plan.getStops()) {
            for (DeliveryStopAllocation alloc : stop.getAllocations()) {
                String details = alloc.isHasShortage()
                        ? String.format("Relief supplies partially reserved (%.1f/%.1f %s %s) under approved DeliveryPlan #%d. Shortage: %.1f %s. Awaiting vehicle assignment.",
                                alloc.getAllocatedQuantity(), alloc.getPlannedQuantity(), alloc.getUnit(), alloc.getSupplyItemType(), planId, alloc.getShortageQuantity(), alloc.getUnit())
                        : String.format("Relief supplies fully reserved (%.1f %s %s) under approved DeliveryPlan #%d. Awaiting vehicle assignment.",
                                alloc.getAllocatedQuantity(), alloc.getUnit(), alloc.getSupplyItemType(), planId);

                boolean auditOk = supplyRequestGateway.recordRequestAuditEvent(
                        alloc.getRequestId(),
                        "SUPPLIES_RESERVED",
                        officerName != null ? officerName : "LOGISTICS_OFFICER",
                        details
                );

                if (!auditOk) {
                    throw new IllegalStateException("Failed to record required audit event for Request #" +
                            alloc.getRequestId() + "; aborting delivery plan approval to preserve audit integrity.");
                }
            }
        }

        DeliveryPlan saved = deliveryPlanRepository.save(plan);
        log.info("Delivery plan #{} successfully approved by officer '{}'", planId, officerName);

        return mapToPlanDTO(saved);
    }

    @Override
    @Transactional
    public DeliveryPlanResponseDTO rejectDeliveryPlan(Long planId, String reason, String officerName) {
        if (planId == null) {
            throw new IllegalArgumentException("Plan ID cannot be null");
        }

        DeliveryPlan plan = deliveryPlanRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery plan not found with ID: " + planId));

        if (plan.getApprovalStatus() != PlanApprovalStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT plans can be rejected. Current status: " + plan.getApprovalStatus());
        }

        plan.reject(reason);
        DeliveryPlan saved = deliveryPlanRepository.save(plan);
        log.info("Delivery plan #{} rejected. Reason: {}", planId, reason);

        return mapToPlanDTO(saved);
    }

    @Override
    @Transactional
    public DeliveryPlanResponseDTO expireDeliveryPlan(Long planId, String reason, String officerName) {
        if (planId == null) {
            throw new IllegalArgumentException("Plan ID cannot be null");
        }

        DeliveryPlan plan = deliveryPlanRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery plan not found with ID: " + planId));

        if (plan.getApprovalStatus() == PlanApprovalStatus.EXPIRED) {
            return mapToPlanDTO(plan);
        }

        // If the plan was APPROVED, release any active warehouse inventory reservations
        if (plan.getApprovalStatus() == PlanApprovalStatus.APPROVED) {
            List<DepotStockAllocationDTO> toRelease = plan.getDepotAllocations().stream()
                    .filter(PlanDepotAllocation::isReserved)
                    .map(pda -> new DepotStockAllocationDTO(
                            pda.getDepot().getDepotId(),
                            pda.getDepot().getDepotName(),
                            pda.getSupplyItemType(),
                            pda.getAllocatedQuantity(),
                            pda.getUnit()
                    ))
                    .toList();

            if (!toRelease.isEmpty()) {
                multiDepotSourcingService.releaseSourcingAllocation(toRelease);
                plan.getDepotAllocations().forEach(pda -> pda.setReserved(false));
            }

            // Release any assigned vehicle back to available fleet
            if (plan.getAssignedVehicle() != null) {
                DeliveryVehicle vehicle = plan.getAssignedVehicle();
                vehicle.setAvailable(true);
                deliveryVehicleRepository.save(vehicle);
                plan.setAssignedVehicle(null);
            }

            // Record audit event that reservations were released
            for (DeliveryStop stop : plan.getStops()) {
                for (DeliveryStopAllocation alloc : stop.getAllocations()) {
                    supplyRequestGateway.recordRequestAuditEvent(
                            alloc.getRequestId(),
                            "SUPPLIES_RELEASED",
                            officerName != null ? officerName : "LOGISTICS_OFFICER",
                            String.format("Reserved supplies (%.1f %s %s) released due to DeliveryPlan #%d expiration: %s",
                                    alloc.getAllocatedQuantity(), alloc.getUnit(), alloc.getSupplyItemType(), planId, reason != null ? reason : "Expired")
                    );
                }
            }
        }

        plan.expire(reason);
        DeliveryPlan saved = deliveryPlanRepository.save(plan);
        log.info("Delivery plan #{} expired. Reason: {}", planId, reason);

        return mapToPlanDTO(saved);
    }

    @Override
    @Transactional
    public DeliveryPlanResponseDTO rejectAndCreatePlan(Long oldPlanId, RejectAndCreatePlanRequestDTO request) {
        if (request == null || request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new IllegalArgumentException("Rejection and replanning reason is required");
        }
        if (oldPlanId == null) {
            throw new IllegalArgumentException("Old Plan ID cannot be null");
        }

        DeliveryPlan oldPlan = deliveryPlanRepository.findById(oldPlanId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery plan not found with ID: " + oldPlanId));

        if (oldPlan.getApprovalStatus() == PlanApprovalStatus.APPROVED) {
            throw new IllegalStateException("Approved delivery plans cannot be rejected; they must be expired or cancelled.");
        }

        if (request.getStartDepotId() == null) {
            throw new IllegalArgumentException("Start depot must be selected");
        }

        Depot startDepot = depotRepository.findById(request.getStartDepotId())
                .orElseThrow(() -> new IllegalArgumentException("Start depot not found with ID: " + request.getStartDepotId()));
        if (!startDepot.isActive()) {
            throw new IllegalArgumentException("Selected start depot is inactive: " + startDepot.getDepotName());
        }

        if (request.getStops() == null || request.getStops().isEmpty()) {
            throw new IllegalArgumentException("At least one delivery stop must be specified");
        }

        String officerName = (request.getOfficerName() != null && !request.getOfficerName().trim().isEmpty())
                ? request.getOfficerName().trim() : "LOGISTICS_OFFICER";

        // 1. Validate Stops and Allocations, Tally Stock and Cargo Load
        // Ensure any active reservations from the old plan are released prior to stock checks to prevent double-counting
        List<DepotStockAllocationDTO> oldPlanReserved = oldPlan.getDepotAllocations().stream()
                .filter(PlanDepotAllocation::isReserved)
                .map(pda -> new DepotStockAllocationDTO(
                        pda.getDepot().getDepotId(),
                        pda.getDepot().getDepotName(),
                        pda.getSupplyItemType(),
                        pda.getAllocatedQuantity(),
                        pda.getUnit()
                ))
                .toList();

        if (!oldPlanReserved.isEmpty()) {
            multiDepotSourcingService.releaseSourcingAllocation(oldPlanReserved);
            oldPlan.getDepotAllocations().forEach(pda -> pda.setReserved(false));
        }

        Map<String, Double> stockNeededByDepotAndItem = new HashMap<>(); // "depotId:ITEM_TYPE" -> qty
        int foodPackets = 0;
        double waterLitres = 0.0;
        int medicalKits = 0;

        for (int i = 0; i < request.getStops().size(); i++) {
            ManualDeliveryStopDTO stopDTO = request.getStops().get(i);
            if (stopDTO.getZoneId() == null) {
                throw new IllegalArgumentException("Stop #" + (i + 1) + " must reference a valid Zone ID");
            }
            Zone zone = zoneRepository.findById(stopDTO.getZoneId())
                    .orElseThrow(() -> new IllegalArgumentException("Zone not found with ID: " + stopDTO.getZoneId()));

            if (stopDTO.getAllocations() == null || stopDTO.getAllocations().isEmpty()) {
                throw new IllegalArgumentException("Stop #" + (i + 1) + " (" + zone.getZoneName() + ") must have at least one supply allocation");
            }

            for (ManualStopAllocationDTO allocDTO : stopDTO.getAllocations()) {
                if (allocDTO.getRequestId() == null) {
                    throw new IllegalArgumentException("Allocation must specify a canonical Request ID");
                }
                EmergencyRequest req = supplyRequestGateway.getRequestById(allocDTO.getRequestId())
                        .orElseThrow(() -> new IllegalArgumentException("Canonical emergency request not found with ID: " + allocDTO.getRequestId()));

                if (allocDTO.getQuantity() == null || allocDTO.getQuantity() <= 0.0) {
                    throw new IllegalArgumentException("Allocation quantity for Request #" + allocDTO.getRequestId() + " must be positive");
                }

                double remainingDemand = supplyRequestIntakeService.getRemainingDemand(allocDTO.getRequestId(), oldPlanId);
                if (allocDTO.getQuantity() > remainingDemand + 0.001) {
                    throw new IllegalArgumentException("Allocation quantity (" + allocDTO.getQuantity() + ") exceeds remaining demand (" + remainingDemand + ") for Request #" + allocDTO.getRequestId());
                }

                if (allocDTO.getSourceDepotId() == null) {
                    throw new IllegalArgumentException("Allocation must specify a source Depot ID");
                }
                Depot supplyingDepot = depotRepository.findById(allocDTO.getSourceDepotId())
                        .orElseThrow(() -> new IllegalArgumentException("Supplying depot not found with ID: " + allocDTO.getSourceDepotId()));
                if (!supplyingDepot.isActive()) {
                    throw new IllegalArgumentException("Supplying depot is inactive: " + supplyingDepot.getDepotName());
                }

                SupplyItemType itemType = allocDTO.getSupplyItemType() != null
                        ? allocDTO.getSupplyItemType() : supplyRequestGateway.getSupplyItemType(req);

                String stockKey = supplyingDepot.getDepotId() + ":" + itemType.name();
                stockNeededByDepotAndItem.merge(stockKey, allocDTO.getQuantity(), Double::sum);

                if (itemType == SupplyItemType.FOOD_RATIONS) {
                    foodPackets += (int) Math.round(allocDTO.getQuantity());
                } else if (itemType == SupplyItemType.POTABLE_WATER) {
                    waterLitres += allocDTO.getQuantity();
                } else if (itemType == SupplyItemType.MEDICAL_KIT) {
                    medicalKits += (int) Math.round(allocDTO.getQuantity());
                }
            }
        }

        // 2. Check Stock Availability at each Supplying Depot
        for (Map.Entry<String, Double> entry : stockNeededByDepotAndItem.entrySet()) {
            String[] parts = entry.getKey().split(":");
            Long dId = Long.parseLong(parts[0]);
            SupplyItemType it = SupplyItemType.valueOf(parts[1]);
            Double required = entry.getValue();

            Depot d = depotRepository.findById(dId).orElseThrow();
            double available = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(dId, it)
                    .map(DepotInventory::getAvailableQuantity).orElse(0.0);

            if (available < required) {
                double shortage = required - available;
                throw new IllegalStateException(String.format("Insufficient stock at %s for %s. Required: %.1f, Available: %.1f (Shortage: %.1f)",
                        d.getDepotName(), it, required, available, shortage));
            }
        }

        // 3. Check Vehicle Cargo Capacity
        CargoLoad manualLoad = CargoLoad.compute(foodPackets, waterLitres, medicalKits);
        if (deliveryVehicleRepository.count() > 0) {
            List<DeliveryVehicle> availableVehicles = deliveryVehicleRepository.findByActiveTrueAndAvailableTrue();
            boolean fitsVehicle = availableVehicles.stream().anyMatch(v ->
                    manualLoad.getTotalWeightKg() <= v.getMaxCargoWeightKg() &&
                    manualLoad.getTotalVolumeM3() <= v.getMaxCargoVolumeM3()
            );
            if (!fitsVehicle) {
                double maxWeight = availableVehicles.stream().mapToDouble(DeliveryVehicle::getMaxCargoWeightKg).max().orElse(0.0);
                throw new IllegalStateException(String.format("Cargo weight (%.1f kg) and/or volume (%.3f m³) exceeds available vehicle capacity (max %.1f kg)",
                        manualLoad.getTotalWeightKg(), manualLoad.getTotalVolumeM3(), maxWeight));
            }
        }

        // 4. Compute Route via Dijkstra
        roadNetworkService.registerLocationIfAbsent(startDepot.getDepotName(),
                startDepot.getZone() != null ? startDepot.getZone().getZoneName() : "Zone A");

        double totalDistance = 0.0;
        double totalTime = 0.0;
        String prevLoc = startDepot.getDepotName();
        List<String> routeSegments = new ArrayList<>();
        routeSegments.add(startDepot.getDepotName());

        for (int i = 0; i < request.getStops().size(); i++) {
            ManualDeliveryStopDTO stopDTO = request.getStops().get(i);
            Zone zone = zoneRepository.findById(stopDTO.getZoneId()).orElseThrow();
            roadNetworkService.registerLocationIfAbsent(zone.getZoneName(), zone.getZoneName());

            RoadNetworkService.PathResult leg = roadNetworkService.findShortestPath(prevLoc, zone.getZoneName());
            if (!leg.reachable()) {
                throw new IllegalStateException("Stop '" + zone.getZoneName() + "' is unreachable: " + leg.errorMessage());
            }

            totalDistance += leg.totalDistanceKm();
            totalTime += leg.totalTravelTimeMinutes();
            routeSegments.add(zone.getZoneName());
            prevLoc = zone.getZoneName();
        }

        // 5. Reject Old Plan
        oldPlan.reject("Replaced by manual plan: " + request.getReason().trim());
        deliveryPlanRepository.save(oldPlan);

        // 6. Create New Plan in DRAFT Status
        DeliveryPlan newPlan = new DeliveryPlan();
        newPlan.setApprovalStatus(PlanApprovalStatus.DRAFT);
        newPlan.setSourceDepot(startDepot);
        newPlan.setRouteSummary(String.join(" -> ", routeSegments) + String.format(" (%.1f km, ~%.0f mins)", totalDistance, totalTime));
        newPlan.setEstimatedTotalDistanceKm(Math.round(totalDistance * 10.0) / 10.0);
        newPlan.setEstimatedTravelTimeMinutes(Math.round(totalTime * 10.0) / 10.0);
        newPlan.setNotes("Manual Plan configured by " + officerName +
                (request.getNotes() != null && !request.getNotes().isBlank() ? " (" + request.getNotes().trim() + ")" : "") +
                " | Replaced Plan #" + oldPlanId + " - Reason: " + request.getReason().trim());
        newPlan.setSelectionReason("Manual officer configuration replacing Plan #" + oldPlanId + ". Reason: " + request.getReason().trim());

        // Add Stops and Allocations
        for (int i = 0; i < request.getStops().size(); i++) {
            ManualDeliveryStopDTO stopDTO = request.getStops().get(i);
            Zone zone = zoneRepository.findById(stopDTO.getZoneId()).orElseThrow();
            int seq = stopDTO.getStopSequence() != null ? stopDTO.getStopSequence() : (i + 1);

            DeliveryStop stop = new DeliveryStop(
                    newPlan,
                    seq,
                    zone,
                    DeliveryStopStatus.PENDING,
                    null,
                    stopDTO.getNotes() != null ? stopDTO.getNotes() : ("Manual stop for " + zone.getZoneName())
            );
            newPlan.addStop(stop);

            for (ManualStopAllocationDTO allocDTO : stopDTO.getAllocations()) {
                EmergencyRequest req = supplyRequestGateway.getRequestById(allocDTO.getRequestId()).orElseThrow();
                SupplyItemType it = allocDTO.getSupplyItemType() != null
                        ? allocDTO.getSupplyItemType() : supplyRequestGateway.getSupplyItemType(req);

                DeliveryStopAllocation alloc = new DeliveryStopAllocation(
                        stop,
                        allocDTO.getRequestId(),
                        it,
                        allocDTO.getQuantity(),
                        allocDTO.getQuantity(),
                        it.getDefaultUnit(),
                        allocDTO.getNotes() != null ? allocDTO.getNotes() : "Manually configured allocation"
                );
                stop.addAllocation(alloc);
            }
        }

        // Add PlanDepotAllocations
        for (Map.Entry<String, Double> entry : stockNeededByDepotAndItem.entrySet()) {
            String[] parts = entry.getKey().split(":");
            Long dId = Long.parseLong(parts[0]);
            SupplyItemType it = SupplyItemType.valueOf(parts[1]);
            Depot supplyingDepot = depotRepository.findById(dId).orElseThrow();

            PlanDepotAllocation pda = new PlanDepotAllocation(
                    newPlan,
                    supplyingDepot,
                    it,
                    entry.getValue(),
                    it.getDefaultUnit()
            );
            newPlan.addDepotAllocation(pda);
        }

        DeliveryPlan savedNewPlan = deliveryPlanRepository.save(newPlan);

        // 7. Record DeliveryAuditLog
        DeliveryAuditLog auditLog = new DeliveryAuditLog(
                oldPlanId,
                savedNewPlan.getPlanId(),
                "REJECT_AND_REPLACE",
                request.getReason().trim(),
                officerName,
                String.format("DeliveryPlan #%d rejected by officer '%s' and replaced with manual DeliveryPlan #%d. Reason: %s",
                        oldPlanId, officerName, savedNewPlan.getPlanId(), request.getReason().trim())
        );
        deliveryAuditLogRepository.save(auditLog);

        // Record audit event in Person 1's request history for each affected request
        for (DeliveryStop stop : savedNewPlan.getStops()) {
            for (DeliveryStopAllocation alloc : stop.getAllocations()) {
                supplyRequestGateway.recordRequestAuditEvent(
                        alloc.getRequestId(),
                        "PLAN_REPLACED",
                        officerName,
                        String.format("Included in replacement manual DeliveryPlan #%d after Plan #%d rejection. Reason: %s",
                                savedNewPlan.getPlanId(), oldPlanId, request.getReason().trim())
                );
            }
        }

        log.info("Successfully rejected Plan #{} and created manual replacement Plan #{}. Reason: {}",
                oldPlanId, savedNewPlan.getPlanId(), request.getReason().trim());

        return mapToPlanDTO(savedNewPlan);
    }

    @Override
    public List<DeliveryAuditLogResponseDTO> getDeliveryAuditLogs() {
        return deliveryAuditLogRepository.findAllByOrderByTimestampDesc().stream()
                .map(DeliveryAuditLogResponseDTO::fromEntity)
                .toList();
    }

    // Mapping helper methods
    private DeliveryPlanResponseDTO mapToPlanDTO(DeliveryPlan plan) {
        if (plan == null) return null;

        List<DeliveryStopResponseDTO> stopDTOs = plan.getStops().stream()
                .map(this::mapToStopDTO)
                .toList();

        List<PlanDepotAllocationResponseDTO> pdaDTOs = plan.getDepotAllocations().stream()
                .map(this::mapToDepotAllocDTO)
                .toList();

        boolean hasShortage = plan.getStops().stream()
                .flatMap(s -> s.getAllocations().stream())
                .anyMatch(DeliveryStopAllocation::isHasShortage);

        Long vehicleId = plan.getAssignedVehicle() != null ? plan.getAssignedVehicle().getVehicleId() : null;
        String vehicleReg = plan.getAssignedVehicle() != null ? plan.getAssignedVehicle().getRegistrationNumber() : null;
        String vehicleType = plan.getAssignedVehicle() != null && plan.getAssignedVehicle().getVehicleType() != null
                ? plan.getAssignedVehicle().getVehicleType().name() : null;

        DeliveryPlanResponseDTO dto = new DeliveryPlanResponseDTO(
                plan.getPlanId(),
                plan.getApprovalStatus(),
                plan.getRouteSummary(),
                plan.getTotalPlannedStops(),
                plan.getEstimatedTotalDistanceKm(),
                plan.getEstimatedTravelTimeMinutes(),
                plan.getNotes(),
                plan.getCreatedAt(),
                plan.getApprovedAt(),
                plan.getApprovedBy(),
                hasShortage,
                vehicleId,
                vehicleReg,
                vehicleType,
                stopDTOs,
                pdaDTOs
        );
        dto.setSelectionReason(plan.getSelectionReason());
        dto.setSplitGroupId(plan.getSplitGroupId());
        return dto;
    }

    private DeliveryStopResponseDTO mapToStopDTO(DeliveryStop stop) {
        List<StopAllocationResponseDTO> allocDTOs = stop.getAllocations().stream()
                .map(this::mapToAllocationDTO)
                .toList();

        return new DeliveryStopResponseDTO(
                stop.getStopId(),
                stop.getStopSequence(),
                stop.getZone() != null ? stop.getZone().getZoneId() : null,
                stop.getZone() != null ? stop.getZone().getZoneName() : null,
                stop.getStatus(),
                stop.getNotes(),
                allocDTOs
        );
    }

    private StopAllocationResponseDTO mapToAllocationDTO(DeliveryStopAllocation alloc) {
        return new StopAllocationResponseDTO(
                alloc.getAllocationId(),
                alloc.getRequestId(),
                alloc.getSupplyItemType(),
                alloc.getPlannedQuantity(),
                alloc.getAllocatedQuantity(),
                alloc.getUnit(),
                alloc.isHasShortage(),
                alloc.getShortageQuantity(),
                alloc.getNotes()
        );
    }

    private PlanDepotAllocationResponseDTO mapToDepotAllocDTO(PlanDepotAllocation pda) {
        return new PlanDepotAllocationResponseDTO(
                pda.getPlanDepotAllocationId(),
                pda.getDepot() != null ? pda.getDepot().getDepotId() : null,
                pda.getDepot() != null ? pda.getDepot().getDepotName() : null,
                pda.getSupplyItemType(),
                pda.getAllocatedQuantity(),
                pda.getUnit(),
                pda.isReserved()
        );
    }
}

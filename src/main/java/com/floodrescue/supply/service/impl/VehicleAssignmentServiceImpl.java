package com.floodrescue.supply.service.impl;

import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryStop;
import com.floodrescue.supply.domain.model.DeliveryStopAllocation;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.domain.model.PlanDepotAllocation;
import com.floodrescue.supply.dto.CargoSuitabilityResultDTO;
import com.floodrescue.supply.dto.DeliveryPlanResponseDTO;
import com.floodrescue.supply.dto.DeliveryStopResponseDTO;
import com.floodrescue.supply.dto.OptimizedRouteDTO;
import com.floodrescue.supply.dto.PlanDepotAllocationResponseDTO;
import com.floodrescue.supply.dto.StopAllocationResponseDTO;
import com.floodrescue.supply.gateway.SupplyRequestGateway;
import com.floodrescue.supply.repository.DeliveryPlanRepository;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import com.floodrescue.supply.service.CargoSuitabilityService;
import com.floodrescue.supply.service.RouteOptimizationService;
import com.floodrescue.supply.service.VehicleAssignmentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Implementation of VehicleAssignmentService.
 * Enforces:
 * - Only APPROVED delivery plans can receive vehicles.
 * - Vehicles must be active, available, and have sufficient cargo capacity.
 * - Routes must be validated against the simulated land network before assignment.
 * - Assignment is strictly separated from dispatch (no mission created, no inventory deducted,
 *   canonical Person 1 request statuses preserved).
 */
@Service
@Transactional(readOnly = true)
public class VehicleAssignmentServiceImpl implements VehicleAssignmentService {

    private static final Logger log = LoggerFactory.getLogger(VehicleAssignmentServiceImpl.class);

    private final DeliveryPlanRepository deliveryPlanRepository;
    private final DeliveryVehicleRepository deliveryVehicleRepository;
    private final CargoSuitabilityService cargoSuitabilityService;
    private final RouteOptimizationService routeOptimizationService;
    private final SupplyRequestGateway supplyRequestGateway;

    public VehicleAssignmentServiceImpl(DeliveryPlanRepository deliveryPlanRepository,
                                        DeliveryVehicleRepository deliveryVehicleRepository,
                                        CargoSuitabilityService cargoSuitabilityService,
                                        RouteOptimizationService routeOptimizationService,
                                        SupplyRequestGateway supplyRequestGateway) {
        this.deliveryPlanRepository = deliveryPlanRepository;
        this.deliveryVehicleRepository = deliveryVehicleRepository;
        this.cargoSuitabilityService = cargoSuitabilityService;
        this.routeOptimizationService = routeOptimizationService;
        this.supplyRequestGateway = supplyRequestGateway;
    }

    @Override
    public OptimizedRouteDTO previewRouteForPlan(Long planId) {
        if (planId == null) {
            throw new IllegalArgumentException("Plan ID cannot be null");
        }
        DeliveryPlan plan = deliveryPlanRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery plan not found with ID: " + planId));

        return routeOptimizationService.optimizeRoute(plan);
    }

    @Override
    @Transactional
    public DeliveryPlanResponseDTO assignVehicle(Long planId, Long vehicleId, String officerName) {
        if (planId == null) {
            throw new IllegalArgumentException("Plan ID cannot be null");
        }
        if (vehicleId == null) {
            throw new IllegalArgumentException("Vehicle ID cannot be null");
        }

        // 1. Validate DeliveryPlan
        DeliveryPlan plan = deliveryPlanRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery plan not found with ID: " + planId));

        if (plan.getApprovalStatus() != PlanApprovalStatus.APPROVED) {
            throw new IllegalStateException("Only APPROVED delivery plans can be assigned a vehicle. Current status: " + plan.getApprovalStatus());
        }

        // 2. Validate DeliveryVehicle
        DeliveryVehicle vehicle = deliveryVehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery vehicle not found with ID: " + vehicleId));

        if (!vehicle.isActive()) {
            throw new IllegalStateException("Vehicle '" + vehicle.getRegistrationNumber() + "' is inactive and cannot be assigned.");
        }
        if (!vehicle.isAvailable()) {
            throw new IllegalStateException("Vehicle '" + vehicle.getRegistrationNumber() + "' is currently unavailable.");
        }

        // 3. Validate Cargo Capacity & Suitability
        CargoSuitabilityResultDTO suitability = cargoSuitabilityService.checkSuitability(plan, vehicle);
        if (!suitability.isSuitable()) {
            throw new IllegalStateException("Vehicle '" + vehicle.getRegistrationNumber() + "' is unsuitable for DeliveryPlan #"
                    + planId + ": " + suitability.getRejectionReason());
        }

        // 4. Validate Road Network Connectivity & Optimize Itinerary
        OptimizedRouteDTO route = routeOptimizationService.optimizeRoute(plan);
        if (!route.isReachable()) {
            throw new IllegalStateException("Cannot assign vehicle: Destination route is impassable or blocked. Reason: "
                    + route.getRejectionReason());
        }

        // 5. Update vehicle availability
        if (plan.getAssignedVehicle() != null && !plan.getAssignedVehicle().getVehicleId().equals(vehicle.getVehicleId())) {
            // Restore previous vehicle
            DeliveryVehicle prev = plan.getAssignedVehicle();
            prev.setAvailable(true);
            deliveryVehicleRepository.save(prev);
        }

        vehicle.setAvailable(false);
        deliveryVehicleRepository.save(vehicle);

        // 6. Update plan with assigned vehicle and route details
        plan.setAssignedVehicle(vehicle);
        plan.setRouteSummary(route.getRouteSummary());
        plan.setEstimatedTotalDistanceKm(route.getTotalSimulatedDistanceKm());
        plan.setEstimatedTravelTimeMinutes(route.getTotalSimulatedTravelTimeMinutes());

        DeliveryPlan saved = deliveryPlanRepository.save(plan);
        log.info("Assigned vehicle '{}' ({}) to approved DeliveryPlan #{}",
                vehicle.getRegistrationNumber(), vehicle.getVehicleType(), planId);

        // 7. Informational audit logging without mutating canonical request statuses
        String actor = officerName != null && !officerName.trim().isEmpty() ? officerName.trim() : "LOGISTICS_OFFICER";
        for (DeliveryStop stop : plan.getStops()) {
            for (DeliveryStopAllocation alloc : stop.getAllocations()) {
                supplyRequestGateway.recordRequestAuditEvent(
                        alloc.getRequestId(),
                        "VEHICLE_ASSIGNED",
                        actor,
                        String.format("Transport vehicle %s (%s) assigned to DeliveryPlan #%d. Route: %s. Awaiting mission dispatch.",
                                vehicle.getRegistrationNumber(), vehicle.getVehicleType(), planId, route.getRouteSummary())
                );
            }
        }

        return mapToPlanDTO(saved);
    }

    @Override
    @Transactional
    public DeliveryPlanResponseDTO releaseVehicle(Long planId, String reason, String officerName) {
        if (planId == null) {
            throw new IllegalArgumentException("Plan ID cannot be null");
        }

        DeliveryPlan plan = deliveryPlanRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery plan not found with ID: " + planId));

        if (plan.getAssignedVehicle() == null) {
            throw new IllegalStateException("Delivery plan #" + planId + " does not have an assigned vehicle to release.");
        }

        DeliveryVehicle vehicle = plan.getAssignedVehicle();
        vehicle.setAvailable(true);
        deliveryVehicleRepository.save(vehicle);

        plan.setAssignedVehicle(null);
        DeliveryPlan saved = deliveryPlanRepository.save(plan);
        log.info("Released vehicle '{}' from DeliveryPlan #{}. Reason: {}",
                vehicle.getRegistrationNumber(), planId, reason);

        String actor = officerName != null && !officerName.trim().isEmpty() ? officerName.trim() : "LOGISTICS_OFFICER";
        for (DeliveryStop stop : plan.getStops()) {
            for (DeliveryStopAllocation alloc : stop.getAllocations()) {
                supplyRequestGateway.recordRequestAuditEvent(
                        alloc.getRequestId(),
                        "VEHICLE_RELEASED",
                        actor,
                        String.format("Vehicle %s released from DeliveryPlan #%d: %s",
                                vehicle.getRegistrationNumber(), planId, reason != null ? reason : "Assignment released")
                );
            }
        }

        return mapToPlanDTO(saved);
    }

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

        return new DeliveryPlanResponseDTO(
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


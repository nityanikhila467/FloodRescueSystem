package com.floodrescue.supply.service;

import com.floodrescue.supply.dto.DeliveryPlanResponseDTO;
import com.floodrescue.supply.dto.OptimizedRouteDTO;

/**
 * Service interface for assigning and releasing transport fleet vehicles for approved DeliveryPlans.
 */
public interface VehicleAssignmentService {

    /**
     * Previews the multi-stop overland route for an approved delivery plan before vehicle assignment.
     */
    OptimizedRouteDTO previewRouteForPlan(Long planId);

    /**
     * Assigns an active, available, and capacity-suitable vehicle to an APPROVED DeliveryPlan.
     * Computes and stores the optimized overland route, and marks the vehicle unavailable.
     * Does NOT dispatch a mission or mutate canonical request statuses.
     */
    DeliveryPlanResponseDTO assignVehicle(Long planId, Long vehicleId, String officerName);

    /**
     * Releases a vehicle assignment from a delivery plan, restoring the vehicle's availability.
     */
    DeliveryPlanResponseDTO releaseVehicle(Long planId, String reason, String officerName);
}


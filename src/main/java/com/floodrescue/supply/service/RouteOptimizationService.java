package com.floodrescue.supply.service;

import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.dto.OptimizedRouteDTO;

/**
 * Service interface for multi-stop overland delivery route planning and optimisation.
 */
public interface RouteOptimizationService {

    /**
     * Optimises the multi-stop routing itinerary for an existing delivery plan by its ID.
     */
    OptimizedRouteDTO optimizeRoute(Long planId);

    /**
     * Optimises the multi-stop routing itinerary for a delivery plan.
     */
    OptimizedRouteDTO optimizeRoute(DeliveryPlan plan);
}


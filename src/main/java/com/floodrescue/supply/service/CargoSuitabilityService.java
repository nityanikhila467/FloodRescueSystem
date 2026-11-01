package com.floodrescue.supply.service;

import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.domain.value.CargoLoad;
import com.floodrescue.supply.dto.CargoSuitabilityResultDTO;

/**
 * Service interface for calculating plan cargo payloads and evaluating vehicle capacity suitability.
 */
public interface CargoSuitabilityService {

    /**
     * Calculates the aggregated gross weight and volumetric cargo payload for a delivery plan.
     */
    CargoLoad calculatePlanCargoLoad(DeliveryPlan plan);

    /**
     * Evaluates whether a vehicle is suitable to transport the cargo of a delivery plan by their IDs.
     */
    CargoSuitabilityResultDTO checkSuitability(Long planId, Long vehicleId);

    /**
     * Evaluates whether a vehicle is suitable to transport the cargo of a delivery plan.
     */
    CargoSuitabilityResultDTO checkSuitability(DeliveryPlan plan, DeliveryVehicle vehicle);
}


package com.floodrescue.supply.service;

import com.floodrescue.supply.dto.DeliveryVehicleResponseDTO;
import com.floodrescue.supply.dto.RegisterVehicleRequestDTO;
import com.floodrescue.supply.dto.UpdateVehicleRequestDTO;

import java.util.List;
import java.util.Optional;

/**
 * Service interface for managing Person 3's overland relief delivery vehicle fleet.
 */
public interface DeliveryFleetService {

    /**
     * Retrieves all active delivery vehicles.
     */
    List<DeliveryVehicleResponseDTO> getAllVehicles();

    /**
     * Retrieves all currently active and available delivery vehicles.
     */
    List<DeliveryVehicleResponseDTO> getAvailableVehicles();

    /**
     * Retrieves a vehicle by its ID.
     */
    Optional<DeliveryVehicleResponseDTO> getVehicleById(Long vehicleId);

    /**
     * Registers a new delivery vehicle into the fleet with uniqueness and capacity checks.
     */
    DeliveryVehicleResponseDTO registerVehicle(RegisterVehicleRequestDTO request);

    /**
     * Updates specifications of an existing delivery vehicle.
     */
    DeliveryVehicleResponseDTO updateVehicle(Long vehicleId, UpdateVehicleRequestDTO request);

    /**
     * Activates or deactivates a delivery vehicle.
     */
    DeliveryVehicleResponseDTO setVehicleActiveStatus(Long vehicleId, boolean active);

    /**
     * Updates the operational availability status of a vehicle.
     */
    DeliveryVehicleResponseDTO setVehicleAvailability(Long vehicleId, boolean available);
}


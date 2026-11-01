package com.floodrescue.supply.service.impl;

import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.dto.DeliveryVehicleResponseDTO;
import com.floodrescue.supply.dto.RegisterVehicleRequestDTO;
import com.floodrescue.supply.dto.UpdateVehicleRequestDTO;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import com.floodrescue.supply.service.DeliveryFleetService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Implementation of DeliveryFleetService managing transport vehicle resources.
 */
@Service
@Transactional(readOnly = true)
public class DeliveryFleetServiceImpl implements DeliveryFleetService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryFleetServiceImpl.class);

    private final DeliveryVehicleRepository deliveryVehicleRepository;

    public DeliveryFleetServiceImpl(DeliveryVehicleRepository deliveryVehicleRepository) {
        this.deliveryVehicleRepository = deliveryVehicleRepository;
    }

    @Override
    public List<DeliveryVehicleResponseDTO> getAllVehicles() {
        return deliveryVehicleRepository.findAll().stream()
                .map(this::mapToDTO)
                .toList();
    }

    @Override
    public List<DeliveryVehicleResponseDTO> getAvailableVehicles() {
        return deliveryVehicleRepository.findByActiveTrueAndAvailableTrue().stream()
                .map(this::mapToDTO)
                .toList();
    }

    @Override
    public Optional<DeliveryVehicleResponseDTO> getVehicleById(Long vehicleId) {
        if (vehicleId == null) return Optional.empty();
        return deliveryVehicleRepository.findById(vehicleId).map(this::mapToDTO);
    }

    @Override
    @Transactional
    public DeliveryVehicleResponseDTO registerVehicle(RegisterVehicleRequestDTO request) {
        if (request == null) {
            throw new IllegalArgumentException("RegisterVehicleRequest cannot be null");
        }
        if (request.getRegistrationNumber() == null || request.getRegistrationNumber().trim().isEmpty()) {
            throw new IllegalArgumentException("Vehicle registration number is required and cannot be blank");
        }

        String regNum = request.getRegistrationNumber().trim().toUpperCase();

        if (deliveryVehicleRepository.findByRegistrationNumber(regNum).isPresent()) {
            throw new IllegalArgumentException("A vehicle with registration number '" + regNum + "' already exists");
        }

        if (request.getVehicleType() == null) {
            throw new IllegalArgumentException("Vehicle type cannot be null");
        }

        double maxWeight = request.getMaxCargoWeightKg();
        double maxVolume = request.getMaxCargoVolumeM3();

        if (request.getVehicleType() == com.floodrescue.supply.domain.enums.VehicleType.BOAT) {
            if (Double.isNaN(maxWeight) || Double.isInfinite(maxWeight) || maxWeight <= 0.0) {
                int cap = request.getPassengerCapacity() != null && request.getPassengerCapacity() > 0 ? request.getPassengerCapacity() : 8;
                maxWeight = Math.max(500.0, cap * 80.0);
            }
            if (Double.isNaN(maxVolume) || Double.isInfinite(maxVolume) || maxVolume <= 0.0) {
                maxVolume = 2.0;
            }
        } else {
            if (Double.isNaN(maxWeight) || Double.isInfinite(maxWeight) || maxWeight <= 0.0) {
                throw new IllegalArgumentException("Maximum cargo weight must be a positive finite value: " + maxWeight);
            }
            if (Double.isNaN(maxVolume) || Double.isInfinite(maxVolume) || maxVolume <= 0.0) {
                throw new IllegalArgumentException("Maximum cargo volume must be a positive finite value: " + maxVolume);
            }
        }

        DeliveryVehicle vehicle = new DeliveryVehicle(
                regNum,
                request.getVehicleType(),
                maxWeight,
                maxVolume,
                true,
                true,
                request.getDescription()
        );

        if (request.getVehicleType() == com.floodrescue.supply.domain.enums.VehicleType.BOAT) {
            String boatName = request.getName() != null && !request.getName().trim().isEmpty() ? request.getName().trim() : regNum;
            int cap = request.getPassengerCapacity() != null && request.getPassengerCapacity() > 0 ? request.getPassengerCapacity() : 8;
            double draft = request.getDraftDepthMeters() != null ? request.getDraftDepthMeters() : 0.4;
            boolean swift = request.getSwiftWaterCapable() != null ? request.getSwiftWaterCapable() : true;
            vehicle.setName(boatName);
            vehicle.setPassengerCapacity(cap);
            vehicle.setDraftDepthMeters(draft);
            vehicle.setSwiftWaterCapable(swift);
        } else if (request.getName() != null && !request.getName().trim().isEmpty()) {
            vehicle.setName(request.getName().trim());
        }

        DeliveryVehicle saved = deliveryVehicleRepository.save(vehicle);
        log.info("Registered new delivery vehicle: ID={}, Reg={}, Type={}", saved.getVehicleId(), saved.getRegistrationNumber(), saved.getVehicleType());

        return mapToDTO(saved);
    }

    @Override
    @Transactional
    public DeliveryVehicleResponseDTO updateVehicle(Long vehicleId, UpdateVehicleRequestDTO request) {
        if (vehicleId == null) {
            throw new IllegalArgumentException("Vehicle ID cannot be null");
        }
        if (request == null) {
            throw new IllegalArgumentException("UpdateVehicleRequest cannot be null");
        }

        DeliveryVehicle vehicle = deliveryVehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery vehicle not found with ID: " + vehicleId));

        if (request.getVehicleType() != null) {
            vehicle.setVehicleType(request.getVehicleType());
        }
        if (request.getMaxCargoWeightKg() != null) {
            vehicle.setMaxCargoWeightKg(request.getMaxCargoWeightKg());
        }
        if (request.getMaxCargoVolumeM3() != null) {
            vehicle.setMaxCargoVolumeM3(request.getMaxCargoVolumeM3());
        }
        if (request.getDescription() != null) {
            vehicle.setDescription(request.getDescription());
        }

        DeliveryVehicle saved = deliveryVehicleRepository.save(vehicle);
        log.info("Updated delivery vehicle ID: {}", vehicleId);

        return mapToDTO(saved);
    }

    @Override
    @Transactional
    public DeliveryVehicleResponseDTO setVehicleActiveStatus(Long vehicleId, boolean active) {
        if (vehicleId == null) {
            throw new IllegalArgumentException("Vehicle ID cannot be null");
        }

        DeliveryVehicle vehicle = deliveryVehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery vehicle not found with ID: " + vehicleId));

        vehicle.setActive(active);
        if (!active) {
            vehicle.setAvailable(false);
        }

        DeliveryVehicle saved = deliveryVehicleRepository.save(vehicle);
        log.info("Updated active status for vehicle ID {}: active={}", vehicleId, active);

        return mapToDTO(saved);
    }

    @Override
    @Transactional
    public DeliveryVehicleResponseDTO setVehicleAvailability(Long vehicleId, boolean available) {
        if (vehicleId == null) {
            throw new IllegalArgumentException("Vehicle ID cannot be null");
        }

        DeliveryVehicle vehicle = deliveryVehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery vehicle not found with ID: " + vehicleId));

        if (available && !vehicle.isActive()) {
            throw new IllegalStateException("Cannot mark inactive vehicle as available. Activate the vehicle first.");
        }

        vehicle.setAvailable(available);
        DeliveryVehicle saved = deliveryVehicleRepository.save(vehicle);
        log.info("Updated availability for vehicle ID {}: available={}", vehicleId, available);

        return mapToDTO(saved);
    }

    private DeliveryVehicleResponseDTO mapToDTO(DeliveryVehicle v) {
        if (v == null) return null;
        return new DeliveryVehicleResponseDTO(
                v.getVehicleId(),
                v.getRegistrationNumber(),
                v.getVehicleType(),
                v.getMaxCargoWeightKg(),
                v.getMaxCargoVolumeM3(),
                v.isAvailable(),
                v.isActive(),
                v.getDescription(),
                v.getName(),
                v.getPassengerCapacity(),
                v.getDraftDepthMeters(),
                v.getSwiftWaterCapable()
        );
    }
}


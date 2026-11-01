package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.enums.VehicleType;

/**
 * DTO for updating an existing delivery vehicle's specifications.
 */
public class UpdateVehicleRequestDTO {

    private VehicleType vehicleType;
    private Double maxCargoWeightKg;
    private Double maxCargoVolumeM3;
    private String description;

    public UpdateVehicleRequestDTO() {
    }

    public UpdateVehicleRequestDTO(VehicleType vehicleType, Double maxCargoWeightKg,
                                   Double maxCargoVolumeM3, String description) {
        this.vehicleType = vehicleType;
        this.maxCargoWeightKg = maxCargoWeightKg;
        this.maxCargoVolumeM3 = maxCargoVolumeM3;
        this.description = description;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(VehicleType vehicleType) {
        this.vehicleType = vehicleType;
    }

    public Double getMaxCargoWeightKg() {
        return maxCargoWeightKg;
    }

    public void setMaxCargoWeightKg(Double maxCargoWeightKg) {
        this.maxCargoWeightKg = maxCargoWeightKg;
    }

    public Double getMaxCargoVolumeM3() {
        return maxCargoVolumeM3;
    }

    public void setMaxCargoVolumeM3(Double maxCargoVolumeM3) {
        this.maxCargoVolumeM3 = maxCargoVolumeM3;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}


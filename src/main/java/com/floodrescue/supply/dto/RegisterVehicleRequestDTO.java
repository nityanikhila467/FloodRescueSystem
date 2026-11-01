package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.enums.VehicleType;

/**
 * DTO for registering a new delivery vehicle into the supply fleet.
 */
public class RegisterVehicleRequestDTO {

    private String registrationNumber;
    private VehicleType vehicleType;
    private double maxCargoWeightKg;
    private double maxCargoVolumeM3;
    private String description;
    private String name;
    private Integer passengerCapacity;
    private Double draftDepthMeters;
    private Boolean swiftWaterCapable;

    public RegisterVehicleRequestDTO() {
    }

    public RegisterVehicleRequestDTO(String registrationNumber, VehicleType vehicleType,
                                     double maxCargoWeightKg, double maxCargoVolumeM3,
                                     String description) {
        this.registrationNumber = registrationNumber;
        this.vehicleType = vehicleType;
        this.maxCargoWeightKg = maxCargoWeightKg;
        this.maxCargoVolumeM3 = maxCargoVolumeM3;
        this.description = description;
    }

    public RegisterVehicleRequestDTO(String registrationNumber, VehicleType vehicleType,
                                     String name, Integer passengerCapacity,
                                     Double draftDepthMeters, Boolean swiftWaterCapable,
                                     String description) {
        this.registrationNumber = registrationNumber;
        this.vehicleType = vehicleType;
        this.name = name;
        this.passengerCapacity = passengerCapacity;
        this.draftDepthMeters = draftDepthMeters;
        this.swiftWaterCapable = swiftWaterCapable;
        this.description = description;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(VehicleType vehicleType) {
        this.vehicleType = vehicleType;
    }

    public double getMaxCargoWeightKg() {
        return maxCargoWeightKg;
    }

    public void setMaxCargoWeightKg(double maxCargoWeightKg) {
        this.maxCargoWeightKg = maxCargoWeightKg;
    }

    public double getMaxCargoVolumeM3() {
        return maxCargoVolumeM3;
    }

    public void setMaxCargoVolumeM3(double maxCargoVolumeM3) {
        this.maxCargoVolumeM3 = maxCargoVolumeM3;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getPassengerCapacity() {
        return passengerCapacity;
    }

    public void setPassengerCapacity(Integer passengerCapacity) {
        this.passengerCapacity = passengerCapacity;
    }

    public Double getDraftDepthMeters() {
        return draftDepthMeters;
    }

    public void setDraftDepthMeters(Double draftDepthMeters) {
        this.draftDepthMeters = draftDepthMeters;
    }

    public Boolean getSwiftWaterCapable() {
        return swiftWaterCapable;
    }

    public void setSwiftWaterCapable(Boolean swiftWaterCapable) {
        this.swiftWaterCapable = swiftWaterCapable;
    }
}


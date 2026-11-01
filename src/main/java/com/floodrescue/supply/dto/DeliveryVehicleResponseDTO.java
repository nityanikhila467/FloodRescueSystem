package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.enums.VehicleType;

/**
 * DTO representing a delivery vehicle resource in Person 3's transport fleet.
 */
public class DeliveryVehicleResponseDTO {

    private Long vehicleId;
    private String registrationNumber;
    private VehicleType vehicleType;
    private double maxCargoWeightKg;
    private double maxCargoVolumeM3;
    private boolean available;
    private boolean active;
    private String description;
    private String name;
    private Integer passengerCapacity;
    private Double draftDepthMeters;
    private Boolean swiftWaterCapable;

    public DeliveryVehicleResponseDTO() {
    }

    public DeliveryVehicleResponseDTO(Long vehicleId, String registrationNumber, VehicleType vehicleType,
                                      double maxCargoWeightKg, double maxCargoVolumeM3,
                                      boolean available, boolean active, String description) {
        this.vehicleId = vehicleId;
        this.registrationNumber = registrationNumber;
        this.vehicleType = vehicleType;
        this.maxCargoWeightKg = maxCargoWeightKg;
        this.maxCargoVolumeM3 = maxCargoVolumeM3;
        this.available = available;
        this.active = active;
        this.description = description;
    }

    public DeliveryVehicleResponseDTO(Long vehicleId, String registrationNumber, VehicleType vehicleType,
                                      double maxCargoWeightKg, double maxCargoVolumeM3,
                                      boolean available, boolean active, String description,
                                      String name, Integer passengerCapacity,
                                      Double draftDepthMeters, Boolean swiftWaterCapable) {
        this.vehicleId = vehicleId;
        this.registrationNumber = registrationNumber;
        this.vehicleType = vehicleType;
        this.maxCargoWeightKg = maxCargoWeightKg;
        this.maxCargoVolumeM3 = maxCargoVolumeM3;
        this.available = available;
        this.active = active;
        this.description = description;
        this.name = name;
        this.passengerCapacity = passengerCapacity;
        this.draftDepthMeters = draftDepthMeters;
        this.swiftWaterCapable = swiftWaterCapable;
    }

    public Long getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(Long vehicleId) {
        this.vehicleId = vehicleId;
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

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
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


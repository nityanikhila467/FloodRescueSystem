package com.floodrescue.supply.domain.model;

import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.domain.value.CargoLoad;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.Objects;

/**
 * Supply Delivery Vehicle JPA Entity.
 * Represents an overland transport resource (van, medium truck, or heavy cargo vehicle)
 * capable of carrying relief cargo under strict gross weight and volumetric limits.
 */
@Entity
@Table(name = "delivery_vehicles")
public class DeliveryVehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "vehicle_id")
    private Long vehicleId;

    @Column(name = "registration_number", nullable = false, unique = true, length = 50)
    private String registrationNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false, length = 30)
    private VehicleType vehicleType;

    @Column(name = "max_cargo_weight_kg", nullable = false)
    private double maxCargoWeightKg;

    @Column(name = "max_cargo_volume_m3", nullable = false)
    private double maxCargoVolumeM3;

    @Column(name = "available", nullable = false)
    private boolean available = true;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "vehicle_name", length = 100)
    private String name;

    @Column(name = "passenger_capacity")
    private Integer passengerCapacity;

    @Column(name = "draft_depth_meters")
    private Double draftDepthMeters;

    @Column(name = "swift_water_capable")
    private Boolean swiftWaterCapable;

    public DeliveryVehicle() {
    }

    public DeliveryVehicle(String registrationNumber, VehicleType vehicleType,
                           double maxCargoWeightKg, double maxCargoVolumeM3,
                           boolean available, boolean active, String description) {
        setRegistrationNumber(registrationNumber);
        setVehicleType(vehicleType);
        setMaxCargoWeightKg(maxCargoWeightKg);
        setMaxCargoVolumeM3(maxCargoVolumeM3);
        this.available = available;
        this.active = active;
        this.description = description != null ? description.trim() : "";
        this.name = this.description.isEmpty() ? registrationNumber : this.description;
    }

    public DeliveryVehicle(Long vehicleId, String registrationNumber, VehicleType vehicleType,
                           double maxCargoWeightKg, double maxCargoVolumeM3,
                           boolean available, boolean active, String description) {
        this(registrationNumber, vehicleType, maxCargoWeightKg, maxCargoVolumeM3, available, active, description);
        this.vehicleId = vehicleId;
    }

    public DeliveryVehicle(String registrationNumber, String name, int passengerCapacity,
                           double draftDepthMeters, boolean swiftWaterCapable,
                           boolean available, boolean active, String description) {
        setRegistrationNumber(registrationNumber);
        this.name = name != null && !name.trim().isEmpty() ? name.trim() : registrationNumber;
        this.vehicleType = VehicleType.BOAT;
        this.passengerCapacity = passengerCapacity;
        this.draftDepthMeters = draftDepthMeters;
        this.swiftWaterCapable = swiftWaterCapable;
        this.maxCargoWeightKg = Math.max(500.0, passengerCapacity * 80.0);
        this.maxCargoVolumeM3 = 2.0;
        this.available = available;
        this.active = active;
        this.description = description != null ? description.trim() : "";
    }

    /**
     * Verifies whether the specified cargo load fits within this vehicle's weight and volume constraints.
     */
    public boolean canCarry(CargoLoad load) {
        if (load == null) return true;
        return load.getTotalWeightKg() <= this.maxCargoWeightKg &&
                load.getTotalVolumeM3() <= this.maxCargoVolumeM3;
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
        if (registrationNumber == null || registrationNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Registration number cannot be null or empty");
        }
        this.registrationNumber = registrationNumber.trim();
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(VehicleType vehicleType) {
        if (vehicleType == null) {
            throw new IllegalArgumentException("VehicleType cannot be null");
        }
        this.vehicleType = vehicleType;
    }

    public double getMaxCargoWeightKg() {
        return maxCargoWeightKg;
    }

    public void setMaxCargoWeightKg(double maxCargoWeightKg) {
        if (vehicleType != VehicleType.BOAT && (Double.isNaN(maxCargoWeightKg) || Double.isInfinite(maxCargoWeightKg) || maxCargoWeightKg <= 0.0)) {
            throw new IllegalArgumentException("Maximum cargo weight must be a positive finite value: " + maxCargoWeightKg);
        }
        this.maxCargoWeightKg = maxCargoWeightKg <= 0.0 && vehicleType == VehicleType.BOAT ? 500.0 : maxCargoWeightKg;
    }

    public double getMaxCargoVolumeM3() {
        return maxCargoVolumeM3;
    }

    public void setMaxCargoVolumeM3(double maxCargoVolumeM3) {
        if (vehicleType != VehicleType.BOAT && (Double.isNaN(maxCargoVolumeM3) || Double.isInfinite(maxCargoVolumeM3) || maxCargoVolumeM3 <= 0.0)) {
            throw new IllegalArgumentException("Maximum cargo volume must be a positive finite value: " + maxCargoVolumeM3);
        }
        this.maxCargoVolumeM3 = maxCargoVolumeM3 <= 0.0 && vehicleType == VehicleType.BOAT ? 2.0 : maxCargoVolumeM3;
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

    public boolean isSwiftWaterCapable() {
        return Boolean.TRUE.equals(this.swiftWaterCapable);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DeliveryVehicle that)) return false;
        if (vehicleId != null && that.vehicleId != null) {
            return Objects.equals(vehicleId, that.vehicleId);
        }
        return Objects.equals(registrationNumber, that.registrationNumber);
    }

    @Override
    public int hashCode() {
        return vehicleId != null ? Objects.hash(vehicleId) : Objects.hash(registrationNumber);
    }

    @Override
    public String toString() {
        return "DeliveryVehicle{" +
                "vehicleId=" + vehicleId +
                ", reg='" + registrationNumber + '\'' +
                ", type=" + vehicleType +
                ", maxWeight=" + String.format("%.1f", maxCargoWeightKg) + " kg" +
                ", maxVol=" + String.format("%.2f", maxCargoVolumeM3) + " m³" +
                ", available=" + available +
                ", active=" + active +
                '}';
    }
}


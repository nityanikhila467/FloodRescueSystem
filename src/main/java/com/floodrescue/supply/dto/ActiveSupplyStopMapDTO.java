package com.floodrescue.supply.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * Read-only DTO representing an ordered delivery stop with its assigned Zone and allocated supplies for the Operations Map.
 */
public class ActiveSupplyStopMapDTO {

    private Long stopId;
    private int stopSequence;
    private Integer zoneId;
    private String zoneName;
    private String zoneNodeKey;
    private String status; // PENDING, ARRIVED, DELIVERED, FAILED
    private double foodAllocated;
    private double waterAllocated;
    private double medicalAllocated;
    private String allocationsSummary;
    private List<ActiveSupplyAllocationDTO> allocations = new ArrayList<>();

    public ActiveSupplyStopMapDTO() {
    }

    public ActiveSupplyStopMapDTO(Long stopId, int stopSequence, Integer zoneId, String zoneName,
                                 String zoneNodeKey, String status, double foodAllocated,
                                 double waterAllocated, double medicalAllocated,
                                 String allocationsSummary, List<ActiveSupplyAllocationDTO> allocations) {
        this.stopId = stopId;
        this.stopSequence = stopSequence;
        this.zoneId = zoneId;
        this.zoneName = zoneName;
        this.zoneNodeKey = zoneNodeKey;
        this.status = status;
        this.foodAllocated = foodAllocated;
        this.waterAllocated = waterAllocated;
        this.medicalAllocated = medicalAllocated;
        this.allocationsSummary = allocationsSummary;
        this.allocations = allocations != null ? allocations : new ArrayList<>();
    }

    public Long getStopId() {
        return stopId;
    }

    public void setStopId(Long stopId) {
        this.stopId = stopId;
    }

    public int getStopSequence() {
        return stopSequence;
    }

    public void setStopSequence(int stopSequence) {
        this.stopSequence = stopSequence;
    }

    public Integer getZoneId() {
        return zoneId;
    }

    public void setZoneId(Integer zoneId) {
        this.zoneId = zoneId;
    }

    public String getZoneName() {
        return zoneName;
    }

    public void setZoneName(String zoneName) {
        this.zoneName = zoneName;
    }

    public String getZoneNodeKey() {
        return zoneNodeKey;
    }

    public void setZoneNodeKey(String zoneNodeKey) {
        this.zoneNodeKey = zoneNodeKey;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public double getFoodAllocated() {
        return foodAllocated;
    }

    public void setFoodAllocated(double foodAllocated) {
        this.foodAllocated = foodAllocated;
    }

    public double getWaterAllocated() {
        return waterAllocated;
    }

    public void setWaterAllocated(double waterAllocated) {
        this.waterAllocated = waterAllocated;
    }

    public double getMedicalAllocated() {
        return medicalAllocated;
    }

    public void setMedicalAllocated(double medicalAllocated) {
        this.medicalAllocated = medicalAllocated;
    }

    public String getAllocationsSummary() {
        return allocationsSummary;
    }

    public void setAllocationsSummary(String allocationsSummary) {
        this.allocationsSummary = allocationsSummary;
    }

    public List<ActiveSupplyAllocationDTO> getAllocations() {
        return allocations;
    }

    public void setAllocations(List<ActiveSupplyAllocationDTO> allocations) {
        this.allocations = allocations != null ? allocations : new ArrayList<>();
    }
}


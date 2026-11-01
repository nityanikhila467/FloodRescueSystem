package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.enums.SupplyItemType;

/**
 * DTO representing an allocation slice for a specific canonical request at a delivery stop.
 */
public class StopAllocationResponseDTO {

    private Long allocationId;
    private Long requestId;
    private SupplyItemType supplyItemType;
    private double plannedQuantity;
    private double allocatedQuantity;
    private String unit;
    private boolean hasShortage;
    private double shortageQuantity;
    private String notes;

    public StopAllocationResponseDTO() {
    }

    public StopAllocationResponseDTO(Long allocationId, Long requestId, SupplyItemType supplyItemType,
                                    double allocatedQuantity, String unit) {
        this(allocationId, requestId, supplyItemType, allocatedQuantity, allocatedQuantity, unit, false, 0.0, null);
    }

    public StopAllocationResponseDTO(Long allocationId, Long requestId, SupplyItemType supplyItemType,
                                    double plannedQuantity, double allocatedQuantity, String unit,
                                    boolean hasShortage, double shortageQuantity, String notes) {
        this.allocationId = allocationId;
        this.requestId = requestId;
        this.supplyItemType = supplyItemType;
        this.plannedQuantity = plannedQuantity;
        this.allocatedQuantity = allocatedQuantity;
        this.unit = unit;
        this.hasShortage = hasShortage;
        this.shortageQuantity = shortageQuantity;
        this.notes = notes;
    }

    public Long getAllocationId() {
        return allocationId;
    }

    public void setAllocationId(Long allocationId) {
        this.allocationId = allocationId;
    }

    public Long getRequestId() {
        return requestId;
    }

    public void setRequestId(Long requestId) {
        this.requestId = requestId;
    }

    public SupplyItemType getSupplyItemType() {
        return supplyItemType;
    }

    public void setSupplyItemType(SupplyItemType supplyItemType) {
        this.supplyItemType = supplyItemType;
    }

    public double getPlannedQuantity() {
        return plannedQuantity;
    }

    public void setPlannedQuantity(double plannedQuantity) {
        this.plannedQuantity = plannedQuantity;
    }

    public double getAllocatedQuantity() {
        return allocatedQuantity;
    }

    public void setAllocatedQuantity(double allocatedQuantity) {
        this.allocatedQuantity = allocatedQuantity;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public boolean isHasShortage() {
        return hasShortage;
    }

    public void setHasShortage(boolean hasShortage) {
        this.hasShortage = hasShortage;
    }

    public double getShortageQuantity() {
        return shortageQuantity;
    }

    public void setShortageQuantity(double shortageQuantity) {
        this.shortageQuantity = shortageQuantity;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}


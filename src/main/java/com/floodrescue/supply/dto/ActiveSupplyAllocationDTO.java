package com.floodrescue.supply.dto;

/**
 * Read-only DTO representing an allocation slice for a specific relief item at a delivery stop on the Operations Map.
 */
public class ActiveSupplyAllocationDTO {

    private Long allocationId;
    private Long requestId;
    private String supplyItemType;
    private double allocatedQuantity;
    private String unit;

    public ActiveSupplyAllocationDTO() {
    }

    public ActiveSupplyAllocationDTO(Long allocationId, Long requestId, String supplyItemType, double allocatedQuantity, String unit) {
        this.allocationId = allocationId;
        this.requestId = requestId;
        this.supplyItemType = supplyItemType;
        this.allocatedQuantity = allocatedQuantity;
        this.unit = unit;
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

    public String getSupplyItemType() {
        return supplyItemType;
    }

    public void setSupplyItemType(String supplyItemType) {
        this.supplyItemType = supplyItemType;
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
}


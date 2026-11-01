package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.enums.SupplyItemType;

/**
 * DTO representing an individual depot's stock allocation slice in a delivery plan.
 */
public class PlanDepotAllocationResponseDTO {

    private Long planDepotAllocationId;
    private Long depotId;
    private String depotName;
    private SupplyItemType supplyItemType;
    private double allocatedQuantity;
    private String unit;
    private boolean isReserved;

    public PlanDepotAllocationResponseDTO() {
    }

    public PlanDepotAllocationResponseDTO(Long planDepotAllocationId, Long depotId, String depotName,
                                         SupplyItemType supplyItemType, double allocatedQuantity,
                                         String unit, boolean isReserved) {
        this.planDepotAllocationId = planDepotAllocationId;
        this.depotId = depotId;
        this.depotName = depotName;
        this.supplyItemType = supplyItemType;
        this.allocatedQuantity = allocatedQuantity;
        this.unit = unit;
        this.isReserved = isReserved;
    }

    public Long getPlanDepotAllocationId() {
        return planDepotAllocationId;
    }

    public void setPlanDepotAllocationId(Long planDepotAllocationId) {
        this.planDepotAllocationId = planDepotAllocationId;
    }

    public Long getDepotId() {
        return depotId;
    }

    public void setDepotId(Long depotId) {
        this.depotId = depotId;
    }

    public String getDepotName() {
        return depotName;
    }

    public void setDepotName(String depotName) {
        this.depotName = depotName;
    }

    public SupplyItemType getSupplyItemType() {
        return supplyItemType;
    }

    public void setSupplyItemType(SupplyItemType supplyItemType) {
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

    public boolean isReserved() {
        return isReserved;
    }

    public void setReserved(boolean reserved) {
        isReserved = reserved;
    }
}


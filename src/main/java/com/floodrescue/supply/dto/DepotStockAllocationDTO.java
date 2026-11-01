package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.enums.SupplyItemType;

import java.util.Objects;

/**
 * DTO representing an allocation slice of supply stock sourced from a specific depot.
 */
public class DepotStockAllocationDTO {

    private Long depotId;
    private String depotName;
    private SupplyItemType supplyItemType;
    private double allocatedQuantity;
    private String unit;

    public DepotStockAllocationDTO() {
    }

    public DepotStockAllocationDTO(Long depotId, String depotName, SupplyItemType supplyItemType, double allocatedQuantity, String unit) {
        this.depotId = depotId;
        this.depotName = depotName;
        this.supplyItemType = supplyItemType;
        this.allocatedQuantity = allocatedQuantity;
        this.unit = unit != null ? unit : (supplyItemType != null ? supplyItemType.getDefaultUnit() : "units");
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DepotStockAllocationDTO that)) return false;
        return Double.compare(that.allocatedQuantity, allocatedQuantity) == 0 &&
                Objects.equals(depotId, that.depotId) &&
                supplyItemType == that.supplyItemType;
    }

    @Override
    public int hashCode() {
        return Objects.hash(depotId, supplyItemType, allocatedQuantity);
    }

    @Override
    public String toString() {
        return "DepotStockAllocationDTO{" +
                "depotId=" + depotId +
                ", depotName='" + depotName + '\'' +
                ", item=" + supplyItemType +
                ", allocated=" + String.format("%.1f", allocatedQuantity) + " " + unit +
                '}';
    }
}


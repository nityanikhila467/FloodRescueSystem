package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.value.SupplyShortage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * DTO representing the outcome of a multi-depot stock sourcing calculation.
 * Encapsulates the requested demand, total quantity found across active depots,
 * depot-by-depot allocations, remaining shortage, and completion status.
 */
public class MultiDepotSourcingResultDTO {

    private SupplyItemType supplyItemType;
    private double requestedQuantity;
    private double totalAllocatedQuantity;
    private List<DepotStockAllocationDTO> allocations = new ArrayList<>();
    private SupplyShortage shortage;
    private boolean fullySourced;
    private String unit;

    public MultiDepotSourcingResultDTO() {
    }

    public MultiDepotSourcingResultDTO(SupplyItemType supplyItemType,
                                       double requestedQuantity,
                                       double totalAllocatedQuantity,
                                       List<DepotStockAllocationDTO> allocations,
                                       SupplyShortage shortage,
                                       boolean fullySourced,
                                       String unit) {
        this.supplyItemType = supplyItemType;
        this.requestedQuantity = requestedQuantity;
        this.totalAllocatedQuantity = totalAllocatedQuantity;
        this.allocations = allocations != null ? new ArrayList<>(allocations) : new ArrayList<>();
        this.shortage = shortage;
        this.fullySourced = fullySourced;
        this.unit = unit != null ? unit : (supplyItemType != null ? supplyItemType.getDefaultUnit() : "units");
    }

    public SupplyItemType getSupplyItemType() {
        return supplyItemType;
    }

    public void setSupplyItemType(SupplyItemType supplyItemType) {
        this.supplyItemType = supplyItemType;
    }

    public double getRequestedQuantity() {
        return requestedQuantity;
    }

    public void setRequestedQuantity(double requestedQuantity) {
        this.requestedQuantity = requestedQuantity;
    }

    public double getTotalAllocatedQuantity() {
        return totalAllocatedQuantity;
    }

    public double getTotalAllocated() {
        return totalAllocatedQuantity;
    }

    public void setTotalAllocatedQuantity(double totalAllocatedQuantity) {
        this.totalAllocatedQuantity = totalAllocatedQuantity;
    }

    public List<DepotStockAllocationDTO> getAllocations() {
        return Collections.unmodifiableList(allocations);
    }

    public void setAllocations(List<DepotStockAllocationDTO> allocations) {
        this.allocations = allocations != null ? new ArrayList<>(allocations) : new ArrayList<>();
    }

    public SupplyShortage getShortage() {
        return shortage;
    }

    public void setShortage(SupplyShortage shortage) {
        this.shortage = shortage;
    }

    public boolean isFullySourced() {
        return fullySourced;
    }

    public void setFullySourced(boolean fullySourced) {
        this.fullySourced = fullySourced;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public double getRemainingShortageQuantity() {
        return shortage != null ? shortage.getShortageQuantity() : Math.max(0.0, requestedQuantity - totalAllocatedQuantity);
    }

    @Override
    public String toString() {
        return "MultiDepotSourcingResultDTO{" +
                "item=" + supplyItemType +
                ", requested=" + String.format("%.1f", requestedQuantity) + " " + unit +
                ", allocated=" + String.format("%.1f", totalAllocatedQuantity) + " " + unit +
                ", fullySourced=" + fullySourced +
                ", depotsCount=" + allocations.size() +
                ", shortage=" + (shortage != null ? String.format("%.1f", shortage.getShortageQuantity()) : "0.0") +
                '}';
    }
}

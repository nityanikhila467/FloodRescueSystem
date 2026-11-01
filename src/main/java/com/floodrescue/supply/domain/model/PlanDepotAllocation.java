package com.floodrescue.supply.domain.model;

import com.floodrescue.supply.domain.enums.SupplyItemType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.Objects;

/**
 * Plan Depot Allocation JPA Entity.
 * Preserves the exact multi-depot sourcing breakdown for a DeliveryPlan.
 * Records the specific depot, supply item type, and quantity sourced from that depot.
 * Tracks whether the allocated stock is currently reserved in depot inventory.
 */
@Entity
@Table(name = "plan_depot_allocations")
public class PlanDepotAllocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "plan_depot_allocation_id")
    private Long planDepotAllocationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id", nullable = false)
    private DeliveryPlan deliveryPlan;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "depot_id", nullable = false)
    private Depot depot;

    @Enumerated(EnumType.STRING)
    @Column(name = "supply_item_type", nullable = false, length = 30)
    private SupplyItemType supplyItemType;

    @Column(name = "allocated_quantity", nullable = false)
    private double allocatedQuantity = 0.0;

    @Column(name = "deducted_quantity", nullable = false)
    private double deductedQuantity = 0.0;

    @Column(name = "released_quantity", nullable = false)
    private double releasedQuantity = 0.0;

    @Column(name = "unit", nullable = false, length = 30)
    private String unit;

    @Column(name = "is_reserved", nullable = false)
    private boolean isReserved = false;

    public PlanDepotAllocation() {
    }

    public PlanDepotAllocation(DeliveryPlan deliveryPlan, Depot depot, SupplyItemType supplyItemType,
                               double allocatedQuantity, String unit) {
        this.deliveryPlan = deliveryPlan;
        setDepot(depot);
        setSupplyItemType(supplyItemType);
        setAllocatedQuantity(allocatedQuantity);
        this.unit = unit != null ? unit.trim() : (supplyItemType != null ? supplyItemType.getDefaultUnit() : "units");
        this.isReserved = false;
    }

    // Getters and Setters
    public Long getPlanDepotAllocationId() {
        return planDepotAllocationId;
    }

    public void setPlanDepotAllocationId(Long planDepotAllocationId) {
        this.planDepotAllocationId = planDepotAllocationId;
    }

    public DeliveryPlan getDeliveryPlan() {
        return deliveryPlan;
    }

    public void setDeliveryPlan(DeliveryPlan deliveryPlan) {
        this.deliveryPlan = deliveryPlan;
    }

    public Depot getDepot() {
        return depot;
    }

    public void setDepot(Depot depot) {
        if (depot == null) {
            throw new IllegalArgumentException("Depot cannot be null");
        }
        this.depot = depot;
    }

    public Long getDepotId() {
        return depot != null ? depot.getDepotId() : null;
    }

    public String getDepotName() {
        return depot != null ? depot.getDepotName() : null;
    }

    public SupplyItemType getSupplyItemType() {
        return supplyItemType;
    }

    public void setSupplyItemType(SupplyItemType supplyItemType) {
        if (supplyItemType == null) {
            throw new IllegalArgumentException("SupplyItemType cannot be null");
        }
        this.supplyItemType = supplyItemType;
    }

    public double getAllocatedQuantity() {
        return allocatedQuantity;
    }

    public void setAllocatedQuantity(double allocatedQuantity) {
        if (Double.isNaN(allocatedQuantity) || Double.isInfinite(allocatedQuantity) || allocatedQuantity < 0.0) {
            throw new IllegalArgumentException("Allocated quantity must be non-negative and finite: " + allocatedQuantity);
        }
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

    public double getDeductedQuantity() {
        return deductedQuantity;
    }

    public void setDeductedQuantity(double deductedQuantity) {
        this.deductedQuantity = Math.max(0.0, deductedQuantity);
    }

    public double getReleasedQuantity() {
        return releasedQuantity;
    }

    public void setReleasedQuantity(double releasedQuantity) {
        this.releasedQuantity = Math.max(0.0, releasedQuantity);
    }

    public double getRemainingReservedQuantity() {
        return Math.max(0.0, allocatedQuantity - deductedQuantity - releasedQuantity);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PlanDepotAllocation that)) return false;
        if (planDepotAllocationId != null && that.planDepotAllocationId != null) {
            return Objects.equals(planDepotAllocationId, that.planDepotAllocationId);
        }
        return Objects.equals(getDepotId(), that.getDepotId()) && supplyItemType == that.supplyItemType;
    }

    @Override
    public int hashCode() {
        return planDepotAllocationId != null ? Objects.hash(planDepotAllocationId) : Objects.hash(getDepotId(), supplyItemType);
    }
}

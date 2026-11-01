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
 * Delivery Stop Allocation JPA Entity.
 * Preserves the exact association between a specific DeliveryStop and a canonical EmergencyRequest.
 * Records the planned demand, quantity actually allocated from active depot stock,
 * and any supply shortage for that specific request.
 */
@Entity
@Table(name = "delivery_stop_allocations")
public class DeliveryStopAllocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "allocation_id")
    private Long allocationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stop_id", nullable = false)
    private DeliveryStop deliveryStop;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Enumerated(EnumType.STRING)
    @Column(name = "supply_item_type", nullable = false, length = 30)
    private SupplyItemType supplyItemType;

    @Column(name = "planned_quantity", nullable = false)
    private double plannedQuantity = 0.0;

    @Column(name = "allocated_quantity", nullable = false)
    private double allocatedQuantity = 0.0;

    @Column(name = "unit", nullable = false, length = 30)
    private String unit;

    @Column(name = "has_shortage", nullable = false)
    private boolean hasShortage = false;

    @Column(name = "shortage_quantity", nullable = false)
    private double shortageQuantity = 0.0;

    @Column(name = "notes", length = 255)
    private String notes;

    public DeliveryStopAllocation() {
    }

    public DeliveryStopAllocation(DeliveryStop deliveryStop, Long requestId, SupplyItemType supplyItemType,
                                  double plannedQuantity, double allocatedQuantity, String unit, String notes) {
        this.deliveryStop = deliveryStop;
        setRequestId(requestId);
        setSupplyItemType(supplyItemType);
        setPlannedQuantity(plannedQuantity);
        setAllocatedQuantity(allocatedQuantity);
        this.unit = unit != null ? unit.trim() : (supplyItemType != null ? supplyItemType.getDefaultUnit() : "units");
        this.notes = notes;
        recalculateShortage();
    }

    public void recalculateShortage() {
        this.shortageQuantity = Math.max(0.0, this.plannedQuantity - this.allocatedQuantity);
        this.hasShortage = this.shortageQuantity > 0.0;
    }

    // Getters and Setters
    public Long getAllocationId() {
        return allocationId;
    }

    public void setAllocationId(Long allocationId) {
        this.allocationId = allocationId;
    }

    public DeliveryStop getDeliveryStop() {
        return deliveryStop;
    }

    public void setDeliveryStop(DeliveryStop deliveryStop) {
        this.deliveryStop = deliveryStop;
    }

    public Long getRequestId() {
        return requestId;
    }

    public void setRequestId(Long requestId) {
        if (requestId == null) {
            throw new IllegalArgumentException("RequestId cannot be null");
        }
        this.requestId = requestId;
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

    public double getPlannedQuantity() {
        return plannedQuantity;
    }

    public void setPlannedQuantity(double plannedQuantity) {
        if (Double.isNaN(plannedQuantity) || Double.isInfinite(plannedQuantity) || plannedQuantity <= 0.0) {
            throw new IllegalArgumentException("Planned quantity must be positive and finite: " + plannedQuantity);
        }
        this.plannedQuantity = plannedQuantity;
        recalculateShortage();
    }

    public double getAllocatedQuantity() {
        return allocatedQuantity;
    }

    public void setAllocatedQuantity(double allocatedQuantity) {
        if (Double.isNaN(allocatedQuantity) || Double.isInfinite(allocatedQuantity) || allocatedQuantity < 0.0) {
            throw new IllegalArgumentException("Allocated quantity must be non-negative and finite: " + allocatedQuantity);
        }
        this.allocatedQuantity = allocatedQuantity;
        recalculateShortage();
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

    public double getShortageQuantity() {
        return shortageQuantity;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DeliveryStopAllocation that)) return false;
        if (allocationId != null && that.allocationId != null) {
            return Objects.equals(allocationId, that.allocationId);
        }
        return Objects.equals(requestId, that.requestId) && supplyItemType == that.supplyItemType;
    }

    @Override
    public int hashCode() {
        return allocationId != null ? Objects.hash(allocationId) : Objects.hash(requestId, supplyItemType);
    }
}

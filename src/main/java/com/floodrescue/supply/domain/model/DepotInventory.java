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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Depot Inventory Stock JPA Entity.
 * Represents physical stock balances of a specific relief item type at a designated depot.
 * Enforces non-negative balances, atomic reserve/release operations, and unique depot-item constraints.
 */
@Entity
@Table(name = "depot_inventory", uniqueConstraints = {
        @UniqueConstraint(name = "uk_depot_supply_type", columnNames = {"depot_id", "supply_item_type"})
})
public class DepotInventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "inventory_id")
    private Long inventoryId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "depot_id", nullable = false)
    private Depot depot;

    @Enumerated(EnumType.STRING)
    @Column(name = "supply_item_type", nullable = false, length = 30)
    private SupplyItemType supplyItemType;

    @Column(name = "available_quantity", nullable = false)
    private double availableQuantity = 0.0;

    @Column(name = "reserved_quantity", nullable = false)
    private double reservedQuantity = 0.0;

    @Column(name = "unit", nullable = false, length = 20)
    private String unit;

    @Column(name = "last_updated", nullable = false)
    private LocalDateTime lastUpdated;

    public DepotInventory() {
    }

    public DepotInventory(Depot depot, SupplyItemType supplyItemType, double availableQuantity, double reservedQuantity, String unit) {
        this.depot = depot;
        setSupplyItemType(supplyItemType);
        setAvailableQuantity(availableQuantity);
        setReservedQuantity(reservedQuantity);
        this.unit = unit != null ? unit.trim() : (supplyItemType != null ? supplyItemType.getDefaultUnit() : "units");
        this.lastUpdated = LocalDateTime.now();
    }

    public DepotInventory(Depot depot, SupplyItemType supplyItemType, double availableQuantity) {
        this(depot, supplyItemType, availableQuantity, 0.0, supplyItemType != null ? supplyItemType.getDefaultUnit() : "units");
    }

    @PrePersist
    @PreUpdate
    protected void onPersistOrUpdate() {
        this.lastUpdated = LocalDateTime.now();
        if (this.unit == null && this.supplyItemType != null) {
            this.unit = this.supplyItemType.getDefaultUnit();
        }
    }

    /**
     * Reserves inventory stock during plan approval.
     */
    public synchronized boolean reserve(double amount) {
        if (amount <= 0.0) return true;
        if (this.availableQuantity < amount) {
            return false;
        }
        this.availableQuantity -= amount;
        this.reservedQuantity += amount;
        this.lastUpdated = LocalDateTime.now();
        return true;
    }

    /**
     * Releases reserved stock back to available inventory upon mission cancellation or plan expiration.
     */
    public synchronized void release(double amount) {
        if (amount <= 0.0) return;
        double toRelease = Math.min(amount, this.reservedQuantity);
        this.reservedQuantity -= toRelease;
        this.availableQuantity += toRelease;
        this.lastUpdated = LocalDateTime.now();
    }

    /**
     * Deducts stock from reserved inventory upon confirmed field drop delivery.
     */
    public synchronized void deduct(double amount) {
        if (amount <= 0.0) return;
        double toDeduct = Math.min(amount, this.reservedQuantity);
        this.reservedQuantity -= toDeduct;
        this.lastUpdated = LocalDateTime.now();
    }

    /**
     * Adds fresh stock to available inventory during depot restocking.
     */
    public synchronized void restock(double amount) {
        if (amount < 0.0) {
            throw new IllegalArgumentException("Restock amount cannot be negative: " + amount);
        }
        this.availableQuantity += amount;
        this.lastUpdated = LocalDateTime.now();
    }

    public double getTotalQuantity() {
        return availableQuantity + reservedQuantity;
    }

    public Long getInventoryId() {
        return inventoryId;
    }

    public void setInventoryId(Long inventoryId) {
        this.inventoryId = inventoryId;
    }

    public Depot getDepot() {
        return depot;
    }

    public void setDepot(Depot depot) {
        this.depot = depot;
    }

    public Long getDepotId() {
        return depot != null ? depot.getDepotId() : null;
    }

    public SupplyItemType getSupplyItemType() {
        return supplyItemType;
    }

    public void setSupplyItemType(SupplyItemType supplyItemType) {
        if (supplyItemType == null) {
            throw new IllegalArgumentException("SupplyItemType cannot be null");
        }
        this.supplyItemType = supplyItemType;
        if (this.unit == null) {
            this.unit = supplyItemType.getDefaultUnit();
        }
    }

    public double getAvailableQuantity() {
        return availableQuantity;
    }

    public void setAvailableQuantity(double availableQuantity) {
        if (Double.isNaN(availableQuantity) || Double.isInfinite(availableQuantity) || availableQuantity < 0.0) {
            throw new IllegalArgumentException("Available quantity must be finite and non-negative: " + availableQuantity);
        }
        this.availableQuantity = availableQuantity;
    }

    public double getReservedQuantity() {
        return reservedQuantity;
    }

    public void setReservedQuantity(double reservedQuantity) {
        if (Double.isNaN(reservedQuantity) || Double.isInfinite(reservedQuantity) || reservedQuantity < 0.0) {
            throw new IllegalArgumentException("Reserved quantity must be finite and non-negative: " + reservedQuantity);
        }
        this.reservedQuantity = reservedQuantity;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        if (unit != null && !unit.trim().isEmpty()) {
            this.unit = unit.trim();
        }
    }

    public LocalDateTime getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(LocalDateTime lastUpdated) {
        this.lastUpdated = lastUpdated;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DepotInventory that)) return false;
        if (inventoryId != null && that.inventoryId != null) {
            return Objects.equals(inventoryId, that.inventoryId);
        }
        return Objects.equals(getDepotId(), that.getDepotId()) &&
                supplyItemType == that.supplyItemType;
    }

    @Override
    public int hashCode() {
        return inventoryId != null ? Objects.hash(inventoryId) : Objects.hash(getDepotId(), supplyItemType);
    }

    @Override
    public String toString() {
        return "DepotInventory{" +
                "inventoryId=" + inventoryId +
                ", depot=" + (depot != null ? depot.getDepotName() : "null") +
                ", item=" + supplyItemType +
                ", available=" + String.format("%.1f", availableQuantity) + " " + unit +
                ", reserved=" + String.format("%.1f", reservedQuantity) + " " + unit +
                ", lastUpdated=" + lastUpdated +
                '}';
    }
}


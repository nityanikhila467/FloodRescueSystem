package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.DepotInventory;

import java.time.LocalDateTime;

/**
 * Response DTO representing physical stock balances at a relief supply depot.
 */
public class DepotInventoryResponseDTO {

    private Long inventoryId;
    private Long depotId;
    private String depotName;
    private SupplyItemType supplyItemType;
    private double availableQuantity;
    private double reservedQuantity;
    private double totalQuantity;
    private String unit;
    private LocalDateTime lastUpdated;

    public DepotInventoryResponseDTO() {
    }

    public DepotInventoryResponseDTO(Long inventoryId, Long depotId, String depotName,
                                    SupplyItemType supplyItemType, double availableQuantity,
                                    double reservedQuantity, double totalQuantity,
                                    String unit, LocalDateTime lastUpdated) {
        this.inventoryId = inventoryId;
        this.depotId = depotId;
        this.depotName = depotName;
        this.supplyItemType = supplyItemType;
        this.availableQuantity = availableQuantity;
        this.reservedQuantity = reservedQuantity;
        this.totalQuantity = totalQuantity;
        this.unit = unit;
        this.lastUpdated = lastUpdated;
    }

    public static DepotInventoryResponseDTO fromEntity(DepotInventory entity, Long depotId, String depotName) {
        if (entity == null) return null;
        return new DepotInventoryResponseDTO(
                entity.getInventoryId(),
                depotId != null ? depotId : entity.getDepotId(),
                depotName,
                entity.getSupplyItemType(),
                entity.getAvailableQuantity(),
                entity.getReservedQuantity(),
                entity.getTotalQuantity(),
                entity.getUnit(),
                entity.getLastUpdated()
        );
    }

    public static DepotInventoryResponseDTO fromEntity(DepotInventory entity) {
        if (entity == null) return null;
        Long depotId = entity.getDepotId();
        String depotName = null;
        try {
            if (entity.getDepot() != null) {
                depotName = entity.getDepot().getDepotName();
            }
        } catch (Exception ignored) {
            // Lazy proxy without open session
        }
        return fromEntity(entity, depotId, depotName);
    }

    public Long getInventoryId() {
        return inventoryId;
    }

    public void setInventoryId(Long inventoryId) {
        this.inventoryId = inventoryId;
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

    public double getAvailableQuantity() {
        return availableQuantity;
    }

    public void setAvailableQuantity(double availableQuantity) {
        this.availableQuantity = availableQuantity;
    }

    public double getReservedQuantity() {
        return reservedQuantity;
    }

    public void setReservedQuantity(double reservedQuantity) {
        this.reservedQuantity = reservedQuantity;
    }

    public double getTotalQuantity() {
        return totalQuantity;
    }

    public void setTotalQuantity(double totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public LocalDateTime getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(LocalDateTime lastUpdated) {
        this.lastUpdated = lastUpdated;
    }
}

package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.enums.SupplyItemType;

/**
 * Request DTO for restocking or adding relief supply inventory to a designated depot.
 */
public class AddStockRequestDTO {

    private SupplyItemType supplyItemType;
    private Double quantity;
    private String unit;

    public AddStockRequestDTO() {
    }

    public AddStockRequestDTO(SupplyItemType supplyItemType, Double quantity, String unit) {
        this.supplyItemType = supplyItemType;
        this.quantity = quantity;
        this.unit = unit;
    }

    public SupplyItemType getSupplyItemType() {
        return supplyItemType;
    }

    public void setSupplyItemType(SupplyItemType supplyItemType) {
        this.supplyItemType = supplyItemType;
    }

    public Double getQuantity() {
        return quantity;
    }

    public void setQuantity(Double quantity) {
        this.quantity = quantity;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }
}


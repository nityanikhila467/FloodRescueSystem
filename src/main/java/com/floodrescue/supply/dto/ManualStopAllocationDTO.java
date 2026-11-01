package com.floodrescue.supply.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.floodrescue.supply.domain.enums.SupplyItemType;

/**
 * Payload for a manual allocation within a delivery stop.
 * Resiliently deserializes both 'sourceDepotId' and 'supplyingDepotId'/'depotId',
 * as well as 'supplyItemType' and 'itemType'.
 */
public class ManualStopAllocationDTO {

    @JsonProperty("requestId")
    @JsonAlias({"id", "emergencyRequestId", "reqId"})
    private Long requestId;

    @JsonProperty("supplyItemType")
    @JsonAlias({"itemType", "item", "type", "supplyType"})
    private SupplyItemType supplyItemType;

    @JsonProperty("quantity")
    @JsonAlias({"allocatedQuantity", "qty", "amount"})
    private Double quantity;

    @JsonProperty("sourceDepotId")
    @JsonAlias({"supplyingDepotId", "depotId", "depot_id", "source_depot_id"})
    private Long sourceDepotId;

    @JsonProperty("notes")
    private String notes;

    public ManualStopAllocationDTO() {
    }

    public ManualStopAllocationDTO(Long requestId, SupplyItemType supplyItemType, Double quantity, Long sourceDepotId) {
        this.requestId = requestId;
        this.supplyItemType = supplyItemType;
        this.quantity = quantity;
        this.sourceDepotId = sourceDepotId;
    }

    public ManualStopAllocationDTO(Long requestId, SupplyItemType supplyItemType, Double quantity, Long sourceDepotId, String notes) {
        this.requestId = requestId;
        this.supplyItemType = supplyItemType;
        this.quantity = quantity;
        this.sourceDepotId = sourceDepotId;
        this.notes = notes;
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

    public void setItemType(SupplyItemType itemType) {
        this.supplyItemType = itemType;
    }

    public SupplyItemType getItemType() {
        return supplyItemType;
    }

    public Double getQuantity() {
        return quantity;
    }

    public void setQuantity(Double quantity) {
        this.quantity = quantity;
    }

    public Long getSourceDepotId() {
        return sourceDepotId;
    }

    public void setSourceDepotId(Long sourceDepotId) {
        this.sourceDepotId = sourceDepotId;
    }

    public void setSupplyingDepotId(Long supplyingDepotId) {
        if (supplyingDepotId != null) {
            this.sourceDepotId = supplyingDepotId;
        }
    }

    public Long getSupplyingDepotId() {
        return sourceDepotId;
    }

    public void setDepotId(Long depotId) {
        if (depotId != null) {
            this.sourceDepotId = depotId;
        }
    }

    public Long getDepotId() {
        return sourceDepotId;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}


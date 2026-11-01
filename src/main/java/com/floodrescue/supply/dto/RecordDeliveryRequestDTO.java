package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.enums.SupplyItemType;

/**
 * Request DTO for recording actual delivered relief supplies at an arrived delivery stop.
 */
public class RecordDeliveryRequestDTO {

    private Long requestId;
    private SupplyItemType supplyItemType;
    private double actualDeliveredQuantity;
    private String recordedBy;
    private String notes;

    public RecordDeliveryRequestDTO() {
    }

    public RecordDeliveryRequestDTO(Long requestId, SupplyItemType supplyItemType,
                                   double actualDeliveredQuantity, String recordedBy, String notes) {
        this.requestId = requestId;
        this.supplyItemType = supplyItemType;
        this.actualDeliveredQuantity = actualDeliveredQuantity;
        this.recordedBy = recordedBy;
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

    public double getActualDeliveredQuantity() {
        return actualDeliveredQuantity;
    }

    public void setActualDeliveredQuantity(double actualDeliveredQuantity) {
        this.actualDeliveredQuantity = actualDeliveredQuantity;
    }

    public String getRecordedBy() {
        return recordedBy;
    }

    public void setRecordedBy(String recordedBy) {
        this.recordedBy = recordedBy;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}


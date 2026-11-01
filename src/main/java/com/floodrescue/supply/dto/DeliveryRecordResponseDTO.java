package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.enums.SupplyItemType;

import java.time.LocalDateTime;

/**
 * Response DTO representing a verified DeliveryRecord outcome.
 */
public class DeliveryRecordResponseDTO {

    private Long deliveryRecordId;
    private Long missionId;
    private Long stopId;
    private Long requestId;
    private SupplyItemType supplyItemType;
    private double plannedQuantity;
    private double actualDeliveredQuantity;
    private LocalDateTime deliveryTimestamp;
    private String recordedBy;
    private String notes;
    private boolean fullyDelivered;
    private double undeliveredQuantity;

    public DeliveryRecordResponseDTO() {
    }

    public DeliveryRecordResponseDTO(Long deliveryRecordId, Long missionId, Long stopId,
                                    Long requestId, SupplyItemType supplyItemType,
                                    double plannedQuantity, double actualDeliveredQuantity,
                                    LocalDateTime deliveryTimestamp, String recordedBy,
                                    String notes, boolean fullyDelivered, double undeliveredQuantity) {
        this.deliveryRecordId = deliveryRecordId;
        this.missionId = missionId;
        this.stopId = stopId;
        this.requestId = requestId;
        this.supplyItemType = supplyItemType;
        this.plannedQuantity = plannedQuantity;
        this.actualDeliveredQuantity = actualDeliveredQuantity;
        this.deliveryTimestamp = deliveryTimestamp;
        this.recordedBy = recordedBy;
        this.notes = notes;
        this.fullyDelivered = fullyDelivered;
        this.undeliveredQuantity = undeliveredQuantity;
    }

    public Long getDeliveryRecordId() {
        return deliveryRecordId;
    }

    public void setDeliveryRecordId(Long deliveryRecordId) {
        this.deliveryRecordId = deliveryRecordId;
    }

    public Long getMissionId() {
        return missionId;
    }

    public void setMissionId(Long missionId) {
        this.missionId = missionId;
    }

    public Long getStopId() {
        return stopId;
    }

    public void setStopId(Long stopId) {
        this.stopId = stopId;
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

    public double getPlannedQuantity() {
        return plannedQuantity;
    }

    public void setPlannedQuantity(double plannedQuantity) {
        this.plannedQuantity = plannedQuantity;
    }

    public double getActualDeliveredQuantity() {
        return actualDeliveredQuantity;
    }

    public void setActualDeliveredQuantity(double actualDeliveredQuantity) {
        this.actualDeliveredQuantity = actualDeliveredQuantity;
    }

    public LocalDateTime getDeliveryTimestamp() {
        return deliveryTimestamp;
    }

    public void setDeliveryTimestamp(LocalDateTime deliveryTimestamp) {
        this.deliveryTimestamp = deliveryTimestamp;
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

    public boolean isFullyDelivered() {
        return fullyDelivered;
    }

    public void setFullyDelivered(boolean fullyDelivered) {
        this.fullyDelivered = fullyDelivered;
    }

    public double getUndeliveredQuantity() {
        return undeliveredQuantity;
    }

    public void setUndeliveredQuantity(double undeliveredQuantity) {
        this.undeliveredQuantity = undeliveredQuantity;
    }
}


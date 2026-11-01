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
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Supply Delivery Record JPA Entity.
 * Represents the verified outcome of relief supplies dropped for a canonical EmergencyRequest
 * at a specific delivery stop within an active DeliveryMission.
 *
 * Partial Fulfilment Architecture:
 * Multiple records may reference the same canonical requestId, enabling incremental,
 * multi-stop, or multi-mission fulfillment tracking without modifying Person 1's schema.
 */
@Entity
@Table(name = "delivery_records")
public class DeliveryRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "delivery_record_id")
    private Long deliveryRecordId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "mission_id", nullable = false)
    private DeliveryMission deliveryMission;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "stop_id", nullable = false)
    private DeliveryStop deliveryStop;

    /**
     * Canonical Person 1 EmergencyRequest ID reference.
     * Retained as a foreign ID without JPA entity coupling to preserve Person 1's ownership.
     */
    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Enumerated(EnumType.STRING)
    @Column(name = "supply_item_type", nullable = false, length = 30)
    private SupplyItemType supplyItemType;

    @Column(name = "planned_quantity", nullable = false)
    private double plannedQuantity = 0.0;

    @Column(name = "actual_delivered_quantity", nullable = false)
    private double actualDeliveredQuantity = 0.0;

    @Column(name = "delivery_timestamp", nullable = false)
    private LocalDateTime deliveryTimestamp;

    @Column(name = "recorded_by", length = 100)
    private String recordedBy;

    @Column(name = "notes", length = 255)
    private String notes;

    public DeliveryRecord() {
    }

    public DeliveryRecord(DeliveryMission deliveryMission, DeliveryStop deliveryStop,
                          Long requestId, SupplyItemType supplyItemType,
                          double plannedQuantity, double actualDeliveredQuantity,
                          String recordedBy, String notes) {
        this.deliveryMission = deliveryMission;
        this.deliveryStop = deliveryStop;
        setRequestId(requestId);
        setSupplyItemType(supplyItemType);
        setPlannedQuantity(plannedQuantity);
        setActualDeliveredQuantity(actualDeliveredQuantity);
        this.recordedBy = recordedBy != null ? recordedBy.trim() : "LOGISTICS_OPERATOR";
        this.notes = notes;
        this.deliveryTimestamp = LocalDateTime.now();
    }

    @PrePersist
    protected void onCreate() {
        if (this.deliveryTimestamp == null) {
            this.deliveryTimestamp = LocalDateTime.now();
        }
        if (this.recordedBy == null) {
            this.recordedBy = "LOGISTICS_OPERATOR";
        }
    }

    public boolean isFullyDelivered() {
        return this.actualDeliveredQuantity >= this.plannedQuantity;
    }

    public double getUndeliveredQuantity() {
        return Math.max(0.0, this.plannedQuantity - this.actualDeliveredQuantity);
    }

    public Long getDeliveryRecordId() {
        return deliveryRecordId;
    }

    public void setDeliveryRecordId(Long deliveryRecordId) {
        this.deliveryRecordId = deliveryRecordId;
    }

    public DeliveryMission getDeliveryMission() {
        return deliveryMission;
    }

    public void setDeliveryMission(DeliveryMission deliveryMission) {
        this.deliveryMission = deliveryMission;
    }

    public Long getMissionId() {
        return deliveryMission != null ? deliveryMission.getMissionId() : null;
    }

    public DeliveryStop getDeliveryStop() {
        return deliveryStop;
    }

    public void setDeliveryStop(DeliveryStop deliveryStop) {
        this.deliveryStop = deliveryStop;
    }

    public Long getStopId() {
        return deliveryStop != null ? deliveryStop.getStopId() : null;
    }

    public Long getRequestId() {
        return requestId;
    }

    public void setRequestId(Long requestId) {
        if (requestId == null) {
            throw new IllegalArgumentException("Canonical requestId cannot be null");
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
        if (Double.isNaN(plannedQuantity) || Double.isInfinite(plannedQuantity) || plannedQuantity < 0.0) {
            throw new IllegalArgumentException("Planned quantity must be finite and non-negative: " + plannedQuantity);
        }
        this.plannedQuantity = plannedQuantity;
    }

    public double getActualDeliveredQuantity() {
        return actualDeliveredQuantity;
    }

    public void setActualDeliveredQuantity(double actualDeliveredQuantity) {
        if (Double.isNaN(actualDeliveredQuantity) || Double.isInfinite(actualDeliveredQuantity) || actualDeliveredQuantity < 0.0) {
            throw new IllegalArgumentException("Actual delivered quantity must be finite and non-negative: " + actualDeliveredQuantity);
        }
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DeliveryRecord that)) return false;
        return Objects.equals(deliveryRecordId, that.deliveryRecordId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(deliveryRecordId);
    }

    @Override
    public String toString() {
        return "DeliveryRecord{" +
                "id=" + deliveryRecordId +
                ", reqId=" + requestId +
                ", item=" + supplyItemType +
                ", planned=" + String.format("%.1f", plannedQuantity) +
                ", delivered=" + String.format("%.1f", actualDeliveredQuantity) +
                ", timestamp=" + deliveryTimestamp +
                '}';
    }
}


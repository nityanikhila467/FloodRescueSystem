package com.floodrescue.supply.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.floodrescue.supply.domain.enums.DeliveryStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Supply Delivery Mission JPA Entity.
 * Represents the operational execution run of an approved DeliveryPlan.
 * This is Person 3's own supply delivery mission entity, completely separate
 * from Person 2's RescueMission.
 */
@Entity
@Table(name = "delivery_missions")
public class DeliveryMission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "mission_id")
    private Long missionId;

    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "plan_id", nullable = false, unique = true)
    private DeliveryPlan deliveryPlan;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 20)
    private DeliveryStatus deliveryStatus = DeliveryStatus.PLANNED;

    @Column(name = "dispatch_time")
    private LocalDateTime dispatchTime;

    @Column(name = "completion_time")
    private LocalDateTime completionTime;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @OneToMany(mappedBy = "deliveryMission", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JsonIgnore
    private final List<DeliveryRecord> deliveryRecords = new ArrayList<>();

    public DeliveryMission() {
    }

    public DeliveryMission(DeliveryPlan deliveryPlan, String notes) {
        if (deliveryPlan == null) {
            throw new IllegalArgumentException("Delivery plan cannot be null");
        }
        this.deliveryPlan = deliveryPlan;
        this.notes = notes;
        this.deliveryStatus = DeliveryStatus.PLANNED;
    }

    public synchronized void dispatch() {
        if (this.deliveryStatus != DeliveryStatus.PLANNED) {
            throw new IllegalStateException("Only PLANNED missions can be dispatched. Current status: " + this.deliveryStatus);
        }
        this.deliveryStatus = DeliveryStatus.DISPATCHED;
        this.dispatchTime = LocalDateTime.now();
    }

    public synchronized void markInTransit() {
        if (this.deliveryStatus != DeliveryStatus.DISPATCHED) {
            throw new IllegalStateException("Only DISPATCHED missions can enter IN_TRANSIT. Current status: " + this.deliveryStatus);
        }
        this.deliveryStatus = DeliveryStatus.IN_TRANSIT;
    }

    public synchronized void complete() {
        if (this.deliveryStatus != DeliveryStatus.IN_TRANSIT && this.deliveryStatus != DeliveryStatus.DISPATCHED) {
            throw new IllegalStateException("Only active missions can be completed. Current status: " + this.deliveryStatus);
        }
        this.deliveryStatus = DeliveryStatus.DELIVERED;
        this.completionTime = LocalDateTime.now();
    }

    public synchronized void cancel(String reason) {
        if (this.deliveryStatus == DeliveryStatus.DELIVERED || this.deliveryStatus == DeliveryStatus.CANCELLED) {
            throw new IllegalStateException("Terminal missions cannot be cancelled. Current status: " + this.deliveryStatus);
        }
        this.deliveryStatus = DeliveryStatus.CANCELLED;
        if (reason != null && !reason.trim().isEmpty()) {
            this.notes = (this.notes != null ? this.notes + "\n" : "") + "Cancellation Reason: " + reason.trim();
        }
    }

    public void addDeliveryRecord(DeliveryRecord record) {
        if (record == null) {
            throw new IllegalArgumentException("Delivery record cannot be null");
        }
        if (!this.deliveryRecords.contains(record)) {
            this.deliveryRecords.add(record);
            record.setDeliveryMission(this);
        }
    }

    public Long getMissionId() {
        return missionId;
    }

    public void setMissionId(Long missionId) {
        this.missionId = missionId;
    }

    public DeliveryPlan getDeliveryPlan() {
        return deliveryPlan;
    }

    public void setDeliveryPlan(DeliveryPlan deliveryPlan) {
        if (deliveryPlan == null) {
            throw new IllegalArgumentException("Delivery plan cannot be null");
        }
        this.deliveryPlan = deliveryPlan;
    }

    public Long getPlanId() {
        return deliveryPlan != null ? deliveryPlan.getPlanId() : null;
    }

    public DeliveryStatus getDeliveryStatus() {
        return deliveryStatus;
    }

    public void setDeliveryStatus(DeliveryStatus deliveryStatus) {
        if (deliveryStatus == null) {
            throw new IllegalArgumentException("DeliveryStatus cannot be null");
        }
        this.deliveryStatus = deliveryStatus;
    }

    public LocalDateTime getDispatchTime() {
        return dispatchTime;
    }

    public void setDispatchTime(LocalDateTime dispatchTime) {
        this.dispatchTime = dispatchTime;
    }

    public LocalDateTime getCompletionTime() {
        return completionTime;
    }

    public void setCompletionTime(LocalDateTime completionTime) {
        this.completionTime = completionTime;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public List<DeliveryRecord> getDeliveryRecords() {
        return Collections.unmodifiableList(deliveryRecords);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DeliveryMission that)) return false;
        return Objects.equals(missionId, that.missionId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(missionId);
    }

    @Override
    public String toString() {
        return "DeliveryMission{" +
                "missionId=" + missionId +
                ", planId=" + getPlanId() +
                ", status=" + deliveryStatus +
                ", dispatched=" + dispatchTime +
                ", completed=" + completionTime +
                '}';
    }
}


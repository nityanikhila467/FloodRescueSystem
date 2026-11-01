package com.floodrescue.supply.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.floodrescue.model.Zone;
import com.floodrescue.supply.domain.enums.DeliveryStopStatus;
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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Delivery Stop JPA Entity.
 * Represents an individual stop in a multi-zone supply delivery route.
 * References the canonical Person 1 Zone without cascading deletes.
 */
@Entity
@Table(name = "delivery_stops", uniqueConstraints = {
        @UniqueConstraint(name = "uk_plan_stop_sequence", columnNames = {"plan_id", "stop_sequence"})
})
public class DeliveryStop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "stop_id")
    private Long stopId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id", nullable = false)
    private DeliveryPlan deliveryPlan;

    @Column(name = "stop_sequence", nullable = false)
    private int stopSequence = 1;

    /**
     * Canonical Person 1 Zone reference.
     * Non-cascading to protect Person 1's Zone entity.
     */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "zone_id", nullable = false)
    private Zone zone;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DeliveryStopStatus status = DeliveryStopStatus.PENDING;

    @Column(name = "estimated_arrival_time")
    private LocalDateTime estimatedArrivalTime;

    @Column(name = "actual_arrival_time")
    private LocalDateTime actualArrivalTime;

    @Column(name = "notes", length = 255)
    private String notes;

    @OneToMany(mappedBy = "deliveryStop", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonIgnore
    private final List<DeliveryStopAllocation> allocations = new ArrayList<>();

    public DeliveryStop() {
    }

    public DeliveryStop(DeliveryPlan deliveryPlan, int stopSequence, Zone zone,
                        DeliveryStopStatus status, LocalDateTime estimatedArrivalTime, String notes) {
        this.deliveryPlan = deliveryPlan;
        setStopSequence(stopSequence);
        setZone(zone);
        this.status = status != null ? status : DeliveryStopStatus.PENDING;
        this.estimatedArrivalTime = estimatedArrivalTime;
        this.notes = notes;
    }

    public DeliveryStop(int stopSequence, Zone zone, LocalDateTime estimatedArrivalTime, String notes) {
        this(null, stopSequence, zone, DeliveryStopStatus.PENDING, estimatedArrivalTime, notes);
    }

    public void markArrived() {
        this.status = DeliveryStopStatus.ARRIVED;
        this.actualArrivalTime = LocalDateTime.now();
    }

    public void markDelivered() {
        this.status = DeliveryStopStatus.DELIVERED;
        if (this.actualArrivalTime == null) {
            this.actualArrivalTime = LocalDateTime.now();
        }
    }

    public void markFailed(String reason) {
        this.status = DeliveryStopStatus.FAILED;
        if (reason != null && !reason.trim().isEmpty()) {
            this.notes = (this.notes != null ? this.notes + "; " : "") + "Failed: " + reason.trim();
        }
    }

    public Long getStopId() {
        return stopId;
    }

    public void setStopId(Long stopId) {
        this.stopId = stopId;
    }

    public DeliveryPlan getDeliveryPlan() {
        return deliveryPlan;
    }

    public void setDeliveryPlan(DeliveryPlan deliveryPlan) {
        this.deliveryPlan = deliveryPlan;
    }

    public Long getPlanId() {
        return deliveryPlan != null ? deliveryPlan.getPlanId() : null;
    }

    public int getStopSequence() {
        return stopSequence;
    }

    public void setStopSequence(int stopSequence) {
        if (stopSequence < 1) {
            throw new IllegalArgumentException("Stop sequence number must be at least 1: " + stopSequence);
        }
        this.stopSequence = stopSequence;
    }

    public Zone getZone() {
        return zone;
    }

    public void setZone(Zone zone) {
        if (zone == null) {
            throw new IllegalArgumentException("Target zone cannot be null");
        }
        this.zone = zone;
    }

    public Integer getZoneId() {
        return zone != null ? zone.getZoneId() : null;
    }

    public String getZoneName() {
        return zone != null ? zone.getZoneName() : null;
    }

    public DeliveryStopStatus getStatus() {
        return status;
    }

    public void setStatus(DeliveryStopStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("DeliveryStopStatus cannot be null");
        }
        this.status = status;
    }

    public LocalDateTime getEstimatedArrivalTime() {
        return estimatedArrivalTime;
    }

    public void setEstimatedArrivalTime(LocalDateTime estimatedArrivalTime) {
        this.estimatedArrivalTime = estimatedArrivalTime;
    }

    public LocalDateTime getActualArrivalTime() {
        return actualArrivalTime;
    }

    public void setActualArrivalTime(LocalDateTime actualArrivalTime) {
        this.actualArrivalTime = actualArrivalTime;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public List<DeliveryStopAllocation> getAllocations() {
        return Collections.unmodifiableList(allocations);
    }

    public void addAllocation(DeliveryStopAllocation allocation) {
        if (allocation == null) {
            throw new IllegalArgumentException("Allocation cannot be null");
        }
        if (!allocations.contains(allocation)) {
            allocations.add(allocation);
            allocation.setDeliveryStop(this);
        }
    }

    public void removeAllocation(DeliveryStopAllocation allocation) {
        if (allocation != null && allocations.remove(allocation)) {
            if (allocation.getDeliveryStop() == this) {
                allocation.setDeliveryStop(null);
            }
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DeliveryStop that)) return false;
        Long myId = getStopId();
        Long otherId = that.getStopId();
        if (myId != null && otherId != null) {
            return Objects.equals(myId, otherId);
        }
        return getStopSequence() == that.getStopSequence() &&
                Objects.equals(getPlanId(), that.getPlanId());
    }

    @Override
    public int hashCode() {
        Long myId = getStopId();
        return myId != null ? Objects.hash(myId) : Objects.hash(getPlanId(), getStopSequence());
    }

    @Override
    public String toString() {
        return "DeliveryStop{" +
                "stopId=" + stopId +
                ", seq=" + stopSequence +
                ", zone=" + (zone != null ? zone.getZoneName() : "null") +
                ", status=" + status +
                '}';
    }
}


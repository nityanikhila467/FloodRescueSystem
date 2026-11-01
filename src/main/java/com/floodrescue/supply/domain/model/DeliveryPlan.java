package com.floodrescue.supply.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Multi-Zone Supply Delivery Plan JPA Entity.
 * Represents an officer-reviewable logistical distribution schedule routing a delivery vehicle
 * from source depot(s) through multiple flood-affected zone stops to fulfill relief requests.
 */
@Entity
@Table(name = "delivery_plans")
public class DeliveryPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "plan_id")
    private Long planId;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 20)
    private PlanApprovalStatus approvalStatus = PlanApprovalStatus.DRAFT;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "approved_by", length = 100)
    private String approvedBy;

    @Column(name = "route_summary", length = 255)
    private String routeSummary;

    @Column(name = "estimated_total_distance_km", nullable = false)
    private double estimatedTotalDistanceKm = 0.0;

    @Column(name = "estimated_travel_time_minutes", nullable = false)
    private double estimatedTravelTimeMinutes = 0.0;

    @Column(name = "total_planned_stops", nullable = false)
    private int totalPlannedStops = 0;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "assigned_vehicle_id")
    private DeliveryVehicle assignedVehicle;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "source_depot_id")
    private Depot sourceDepot;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "selection_reason", columnDefinition = "TEXT")
    private String selectionReason;

    @Column(name = "candidate_evaluations_json", columnDefinition = "TEXT")
    private String candidateEvaluationsJson;

    @Column(name = "split_group_id", length = 64)
    private String splitGroupId;

    @OneToMany(mappedBy = "deliveryPlan", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonIgnore
    private final List<DeliveryStop> stops = new ArrayList<>();

    @OneToMany(mappedBy = "deliveryPlan", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonIgnore
    private final List<PlanDepotAllocation> depotAllocations = new ArrayList<>();

    public DeliveryPlan() {
    }

    public DeliveryPlan(Depot sourceDepot, DeliveryVehicle assignedVehicle,
                        String routeSummary, double estimatedTotalDistanceKm,
                        double estimatedTravelTimeMinutes, String notes) {
        this.sourceDepot = sourceDepot;
        this.assignedVehicle = assignedVehicle;
        this.routeSummary = routeSummary;
        setEstimatedTotalDistanceKm(estimatedTotalDistanceKm);
        setEstimatedTravelTimeMinutes(estimatedTravelTimeMinutes);
        this.notes = notes;
        this.approvalStatus = PlanApprovalStatus.DRAFT;
        this.createdAt = LocalDateTime.now();
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.approvalStatus == null) {
            this.approvalStatus = PlanApprovalStatus.DRAFT;
        }
        this.totalPlannedStops = this.stops.size();
    }

    public void addStop(DeliveryStop stop) {
        if (stop == null) {
            throw new IllegalArgumentException("DeliveryStop cannot be null");
        }
        if (!this.stops.contains(stop)) {
            this.stops.add(stop);
            stop.setDeliveryPlan(this);
            this.totalPlannedStops = this.stops.size();
        }
    }

    public void removeStop(DeliveryStop stop) {
        if (stop != null && this.stops.remove(stop)) {
            if (stop.getDeliveryPlan() == this) {
                stop.setDeliveryPlan(null);
            }
            this.totalPlannedStops = this.stops.size();
        }
    }

    public List<PlanDepotAllocation> getDepotAllocations() {
        return Collections.unmodifiableList(depotAllocations);
    }

    public void addDepotAllocation(PlanDepotAllocation depotAllocation) {
        if (depotAllocation == null) {
            throw new IllegalArgumentException("PlanDepotAllocation cannot be null");
        }
        if (!this.depotAllocations.contains(depotAllocation)) {
            this.depotAllocations.add(depotAllocation);
            depotAllocation.setDeliveryPlan(this);
        }
    }

    public void removeDepotAllocation(PlanDepotAllocation depotAllocation) {
        if (depotAllocation != null && this.depotAllocations.remove(depotAllocation)) {
            if (depotAllocation.getDeliveryPlan() == this) {
                depotAllocation.setDeliveryPlan(null);
            }
        }
    }

    public synchronized void approve(String actor) {
        if (this.approvalStatus == PlanApprovalStatus.APPROVED) {
            return;
        }
        if (this.approvalStatus != PlanApprovalStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT plans can be approved. Current status: " + this.approvalStatus);
        }
        this.approvalStatus = PlanApprovalStatus.APPROVED;
        this.approvedAt = LocalDateTime.now();
        this.approvedBy = actor != null ? actor : "LOGISTICS_OFFICER";
    }

    public synchronized void reject(String reason) {
        if (this.approvalStatus == PlanApprovalStatus.APPROVED) {
            throw new IllegalStateException("Approved delivery plans cannot be rejected; they must be cancelled or expired.");
        }
        this.approvalStatus = PlanApprovalStatus.REJECTED;
        if (reason != null && !reason.trim().isEmpty()) {
            this.notes = (this.notes != null ? this.notes + "\n" : "") + "Rejection Reason: " + reason.trim();
        }
    }

    public synchronized void expire(String reason) {
        this.approvalStatus = PlanApprovalStatus.EXPIRED;
        if (reason != null && !reason.trim().isEmpty()) {
            this.notes = (this.notes != null ? this.notes + "\n" : "") + "Expiration Reason: " + reason.trim();
        }
    }

    public boolean isApproved() {
        return this.approvalStatus == PlanApprovalStatus.APPROVED;
    }

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
    }

    public PlanApprovalStatus getApprovalStatus() {
        return approvalStatus;
    }

    public void setApprovalStatus(PlanApprovalStatus approvalStatus) {
        if (approvalStatus == null) {
            throw new IllegalArgumentException("PlanApprovalStatus cannot be null");
        }
        this.approvalStatus = approvalStatus;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(LocalDateTime approvedAt) {
        this.approvedAt = approvedAt;
    }

    public String getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(String approvedBy) {
        this.approvedBy = approvedBy;
    }

    public String getRouteSummary() {
        return routeSummary;
    }

    public void setRouteSummary(String routeSummary) {
        this.routeSummary = routeSummary;
    }

    public double getEstimatedTotalDistanceKm() {
        return estimatedTotalDistanceKm;
    }

    public void setEstimatedTotalDistanceKm(double estimatedTotalDistanceKm) {
        if (Double.isNaN(estimatedTotalDistanceKm) || Double.isInfinite(estimatedTotalDistanceKm) || estimatedTotalDistanceKm < 0.0) {
            throw new IllegalArgumentException("Estimated total distance must be finite and non-negative: " + estimatedTotalDistanceKm);
        }
        this.estimatedTotalDistanceKm = estimatedTotalDistanceKm;
    }

    public double getEstimatedTravelTimeMinutes() {
        return estimatedTravelTimeMinutes;
    }

    public void setEstimatedTravelTimeMinutes(double estimatedTravelTimeMinutes) {
        if (Double.isNaN(estimatedTravelTimeMinutes) || Double.isInfinite(estimatedTravelTimeMinutes) || estimatedTravelTimeMinutes < 0.0) {
            throw new IllegalArgumentException("Estimated travel time must be finite and non-negative: " + estimatedTravelTimeMinutes);
        }
        this.estimatedTravelTimeMinutes = estimatedTravelTimeMinutes;
    }

    public int getTotalPlannedStops() {
        return totalPlannedStops;
    }

    public void setTotalPlannedStops(int totalPlannedStops) {
        this.totalPlannedStops = Math.max(0, totalPlannedStops);
    }

    public DeliveryVehicle getAssignedVehicle() {
        return assignedVehicle;
    }

    public void setAssignedVehicle(DeliveryVehicle assignedVehicle) {
        this.assignedVehicle = assignedVehicle;
    }

    public Depot getSourceDepot() {
        return sourceDepot;
    }

    public void setSourceDepot(Depot sourceDepot) {
        this.sourceDepot = sourceDepot;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getSelectionReason() {
        return selectionReason;
    }

    public void setSelectionReason(String selectionReason) {
        this.selectionReason = selectionReason;
    }

    public String getCandidateEvaluationsJson() {
        return candidateEvaluationsJson;
    }

    public void setCandidateEvaluationsJson(String candidateEvaluationsJson) {
        this.candidateEvaluationsJson = candidateEvaluationsJson;
    }

    public String getSplitGroupId() {
        return splitGroupId;
    }

    public void setSplitGroupId(String splitGroupId) {
        this.splitGroupId = splitGroupId;
    }

    public List<DeliveryStop> getStops() {
        return Collections.unmodifiableList(stops);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DeliveryPlan that)) return false;
        return Objects.equals(planId, that.planId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(planId);
    }

    @Override
    public String toString() {
        return "DeliveryPlan{" +
                "planId=" + planId +
                ", status=" + approvalStatus +
                ", stops=" + totalPlannedStops +
                ", distance=" + String.format("%.1f", estimatedTotalDistanceKm) + " km" +
                ", time=" + String.format("%.1f", estimatedTravelTimeMinutes) + " mins" +
                ", vehicle=" + (assignedVehicle != null ? assignedVehicle.getRegistrationNumber() : "None") +
                ", depot=" + (sourceDepot != null ? sourceDepot.getDepotName() : "None") +
                '}';
    }
}


package com.floodrescue.rescue.domain.model;

import com.floodrescue.rescue.domain.enums.ConstraintFailureType;
import com.floodrescue.rescue.domain.enums.PlanStatus;
import com.floodrescue.rescue.domain.value.PlanScore;
import com.floodrescue.rescue.domain.value.RouteSummary;
import com.floodrescue.rescue.domain.value.TripSchedule;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Domain entity representing a candidate or approved Rescue & Evacuation Plan.
 * Enforces strict lifecycle transitions and post-approval immutability.
 */
public class RescuePlan {

    private final String planId;
    private final Long requestId;
    private final Long assessmentId;

    // Proposed Resources
    private final String boatId;
    private final String boatName;
    private final int boatCapacity;
    private final String teamId;
    private final String teamName;
    private final List<String> requiredEquipment;

    // Proposed Destination
    private final String destinationShelterId;
    private final String destinationShelterName;

    // Route & Operational Execution
    private final RouteSummary routeSummary;
    private final TripSchedule tripSchedule;
    private final double estimatedResponseTimeMinutes;

    // Feasibility & Evaluation
    private final boolean feasible;
    private final List<ConstraintFailureType> failedConstraints;
    private final PlanScore score;
    private String selectionReason;
    private final String rejectionReason;

    // Dynamic Replanning & Revision tracking (Phase 5)
    private boolean revised = false;
    private String supersedesPlanId;
    private String revisionReason;

    // Lifecycle Management
    private PlanStatus status;
    private final LocalDateTime createdAt;
    private LocalDateTime approvedAt;
    private String approvedBy;
    private LocalDateTime expiredAt;
    private String expirationReason;

    public RescuePlan(String planId, Long requestId, Long assessmentId,
                      String boatId, String boatName, int boatCapacity,
                      String teamId, String teamName, List<String> requiredEquipment,
                      String destinationShelterId, String destinationShelterName,
                      RouteSummary routeSummary, TripSchedule tripSchedule,
                      double estimatedResponseTimeMinutes, boolean feasible,
                      List<ConstraintFailureType> failedConstraints, PlanScore score,
                      String selectionReason, String rejectionReason, PlanStatus status) {
        if (planId == null || planId.trim().isEmpty()) {
            throw new IllegalArgumentException("Plan ID cannot be null or empty");
        }
        if (requestId == null) {
            throw new IllegalArgumentException("Target emergency request ID cannot be null");
        }
        this.planId = planId.trim();
        this.requestId = requestId;
        this.assessmentId = assessmentId;
        this.boatId = boatId;
        this.boatName = boatName != null ? boatName : "Unassigned Boat";
        this.boatCapacity = boatCapacity;
        this.teamId = teamId;
        this.teamName = teamName != null ? teamName : "Unassigned Team";
        this.requiredEquipment = requiredEquipment != null ? Collections.unmodifiableList(new ArrayList<>(requiredEquipment)) : Collections.emptyList();
        this.destinationShelterId = destinationShelterId;
        this.destinationShelterName = destinationShelterName != null ? destinationShelterName : "Unassigned Shelter";
        this.routeSummary = routeSummary;
        this.tripSchedule = tripSchedule;
        this.estimatedResponseTimeMinutes = Math.max(0.0, estimatedResponseTimeMinutes);
        this.feasible = feasible;
        this.failedConstraints = failedConstraints != null ? Collections.unmodifiableList(new ArrayList<>(failedConstraints)) : Collections.emptyList();
        this.score = score;
        this.selectionReason = selectionReason != null ? selectionReason : "";
        this.rejectionReason = rejectionReason != null ? rejectionReason : "";
        this.status = status != null ? status : (feasible ? PlanStatus.FEASIBLE : PlanStatus.REJECTED);
        this.createdAt = LocalDateTime.now();
    }

    /**
     * Approves this plan.
     * Enforces transition only from FEASIBLE state.
     */
    public synchronized void approve(String actor) {
        if (this.status == PlanStatus.APPROVED) {
            return; // Idempotent approval
        }
        if (this.status != PlanStatus.FEASIBLE) {
            throw new IllegalStateException("Only a FEASIBLE plan can be approved. Current status: " + this.status);
        }
        this.status = PlanStatus.APPROVED;
        this.approvedAt = LocalDateTime.now();
        this.approvedBy = actor != null ? actor : "OPERATOR";
    }

    /**
     * Rejects this plan with a documented human-readable reason.
     */
    public synchronized void reject(String reason) {
        if (this.status == PlanStatus.APPROVED) {
            throw new IllegalStateException("Approved plans cannot be rejected; they must be expired or replaced through replanning.");
        }
        this.status = PlanStatus.REJECTED;
    }

    /**
     * Expires this plan (e.g., when conditions change, routes block, or a newer plan is approved).
     */
    public synchronized void expire(String reason) {
        this.status = PlanStatus.EXPIRED;
        this.expiredAt = LocalDateTime.now();
        this.expirationReason = reason != null ? reason : "Condition updated";
    }

    public boolean isApproved() {
        return this.status == PlanStatus.APPROVED;
    }

    public boolean isFeasible() {
        return this.feasible;
    }

    public String getPlanId() {
        return planId;
    }

    public Long getRequestId() {
        return requestId;
    }

    public Long getAssessmentId() {
        return assessmentId;
    }

    public String getBoatId() {
        return boatId;
    }

    public String getBoatName() {
        return boatName;
    }

    public int getBoatCapacity() {
        return boatCapacity;
    }

    public String getTeamId() {
        return teamId;
    }

    public String getTeamName() {
        return teamName;
    }

    public List<String> getRequiredEquipment() {
        return requiredEquipment;
    }

    public String getDestinationShelterId() {
        return destinationShelterId;
    }

    public String getDestinationShelterName() {
        return destinationShelterName;
    }

    public RouteSummary getRouteSummary() {
        return routeSummary;
    }

    public TripSchedule getTripSchedule() {
        return tripSchedule;
    }

    public double getEstimatedResponseTimeMinutes() {
        return estimatedResponseTimeMinutes;
    }

    public List<ConstraintFailureType> getFailedConstraints() {
        return failedConstraints;
    }

    public PlanScore getScore() {
        return score;
    }

    public String getSelectionReason() {
        return selectionReason;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public synchronized PlanStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public String getApprovedBy() {
        return approvedBy;
    }

    public LocalDateTime getExpiredAt() {
        return expiredAt;
    }

    public String getExpirationReason() {
        return expirationReason;
    }

    public void setSelectionReason(String selectionReason) {
        this.selectionReason = selectionReason;
    }

    public synchronized void markRevised(String supersedesPlanId, String revisionReason) {
        this.revised = true;
        this.supersedesPlanId = supersedesPlanId;
        this.revisionReason = revisionReason;
    }

    public boolean isRevised() {
        return revised;
    }

    public String getSupersedesPlanId() {
        return supersedesPlanId;
    }

    public String getRevisionReason() {
        return revisionReason;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RescuePlan that)) return false;
        return Objects.equals(planId, that.planId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(planId);
    }

    @Override
    public String toString() {
        return String.format("RescuePlan[%s for Req#%d: Boat=%s, Shelter=%s, Status=%s, Feasible=%b]",
                planId, requestId, boatName, destinationShelterName, status, feasible);
    }
}


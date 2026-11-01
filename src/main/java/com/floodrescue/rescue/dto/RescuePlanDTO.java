package com.floodrescue.rescue.dto;

import com.floodrescue.rescue.domain.enums.ConstraintFailureType;
import com.floodrescue.rescue.domain.enums.PlanStatus;
import com.floodrescue.rescue.domain.model.RescuePlan;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * REST transfer object presenting a candidate or approved RescuePlan.
 * Differentiates recommended, alternative, and rejected plans,
 * and exposes human-readable constraint failure explanations.
 */
public class RescuePlanDTO {

    private String planId;
    private Long requestId;
    private Long assessmentId;

    private String boatId;
    private String boatName;
    private int boatCapacity;
    private String teamId;
    private String teamName;
    private List<String> requiredEquipment;

    private String destinationShelterId;
    private String destinationShelterName;

    private double estimatedResponseTimeMinutes;
    private int tripsNeeded;
    private double totalDurationMinutes;
    private String routeDescription;

    private boolean feasible;
    private List<String> failedConstraints;
    private List<String> failedConstraintExplanations;
    private double score;
    private String scoreExplanation;
    private String selectionReason;
    private String rejectionReason;

    private PlanStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime approvedAt;
    private String approvedBy;

    // Dynamic replanning & revision fields (Phase 5)
    private boolean revised;
    private String supersedesPlanId;
    private String revisionReason;

    public RescuePlanDTO() {
    }

    public static RescuePlanDTO fromDomain(RescuePlan plan) {
        if (plan == null) return null;

        RescuePlanDTO dto = new RescuePlanDTO();
        dto.planId = plan.getPlanId();
        dto.requestId = plan.getRequestId();
        dto.assessmentId = plan.getAssessmentId();

        dto.boatId = plan.getBoatId();
        dto.boatName = plan.getBoatName();
        dto.boatCapacity = plan.getBoatCapacity();
        dto.teamId = plan.getTeamId();
        dto.teamName = plan.getTeamName();
        dto.requiredEquipment = plan.getRequiredEquipment() != null
                ? new ArrayList<>(plan.getRequiredEquipment())
                : Collections.emptyList();

        dto.destinationShelterId = plan.getDestinationShelterId();
        dto.destinationShelterName = plan.getDestinationShelterName();

        dto.estimatedResponseTimeMinutes = plan.getEstimatedResponseTimeMinutes();

        if (plan.getTripSchedule() != null) {
            dto.tripsNeeded = plan.getTripSchedule().getTotalTrips();
            dto.totalDurationMinutes = plan.getTripSchedule().getEstimatedTotalTimeMinutes();
        } else {
            dto.tripsNeeded = 1;
            dto.totalDurationMinutes = dto.estimatedResponseTimeMinutes;
        }

        if (plan.getRouteSummary() != null) {
            dto.routeDescription = String.format("%s -> %s (%.1f km, ~%.0f min)",
                    plan.getRouteSummary().getOrigin(),
                    plan.getRouteSummary().getDestination(),
                    plan.getRouteSummary().getDistanceKm(),
                    plan.getRouteSummary().getEstimatedTravelTimeMinutes());
        } else {
            dto.routeDescription = "Standard operational corridor";
        }

        dto.feasible = plan.isFeasible();

        List<String> codes = new ArrayList<>();
        List<String> explanations = new ArrayList<>();
        if (plan.getFailedConstraints() != null) {
            for (ConstraintFailureType c : plan.getFailedConstraints()) {
                codes.add(c.name());
                explanations.add(c.getDefaultExplanation());
            }
        }
        dto.failedConstraints = codes;
        dto.failedConstraintExplanations = explanations;

        if (plan.getScore() != null) {
            dto.score = plan.getScore().getTotalScore();
            dto.scoreExplanation = plan.getScore().getScoringExplanation();
        } else {
            dto.score = 0.0;
            dto.scoreExplanation = dto.feasible ? "Feasible candidate" : "Failed operational constraints";
        }

        dto.selectionReason = plan.getSelectionReason();
        dto.rejectionReason = plan.getRejectionReason();
        dto.status = plan.getStatus();
        dto.createdAt = plan.getCreatedAt();
        dto.approvedAt = plan.getApprovedAt();
        dto.approvedBy = plan.getApprovedBy();

        dto.revised = plan.isRevised();
        dto.supersedesPlanId = plan.getSupersedesPlanId();
        dto.revisionReason = plan.getRevisionReason();

        return dto;
    }

    public String getPlanId() { return planId; }
    public void setPlanId(String planId) { this.planId = planId; }

    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }

    public Long getAssessmentId() { return assessmentId; }
    public void setAssessmentId(Long assessmentId) { this.assessmentId = assessmentId; }

    public String getBoatId() { return boatId; }
    public void setBoatId(String boatId) { this.boatId = boatId; }

    public String getBoatName() { return boatName; }
    public void setBoatName(String boatName) { this.boatName = boatName; }

    public int getBoatCapacity() { return boatCapacity; }
    public void setBoatCapacity(int boatCapacity) { this.boatCapacity = boatCapacity; }

    public String getTeamId() { return teamId; }
    public void setTeamId(String teamId) { this.teamId = teamId; }

    public String getTeamName() { return teamName; }
    public void setTeamName(String teamName) { this.teamName = teamName; }

    public List<String> getRequiredEquipment() { return requiredEquipment; }
    public void setRequiredEquipment(List<String> requiredEquipment) { this.requiredEquipment = requiredEquipment; }

    public String getDestinationShelterId() { return destinationShelterId; }
    public void setDestinationShelterId(String destinationShelterId) { this.destinationShelterId = destinationShelterId; }

    public String getDestinationShelterName() { return destinationShelterName; }
    public void setDestinationShelterName(String destinationShelterName) { this.destinationShelterName = destinationShelterName; }

    public double getEstimatedResponseTimeMinutes() { return estimatedResponseTimeMinutes; }
    public void setEstimatedResponseTimeMinutes(double estimatedResponseTimeMinutes) { this.estimatedResponseTimeMinutes = estimatedResponseTimeMinutes; }

    public int getTripsNeeded() { return tripsNeeded; }
    public void setTripsNeeded(int tripsNeeded) { this.tripsNeeded = tripsNeeded; }

    public double getTotalDurationMinutes() { return totalDurationMinutes; }
    public void setTotalDurationMinutes(double totalDurationMinutes) { this.totalDurationMinutes = totalDurationMinutes; }

    public String getRouteDescription() { return routeDescription; }
    public void setRouteDescription(String routeDescription) { this.routeDescription = routeDescription; }

    public boolean isFeasible() { return feasible; }
    public void setFeasible(boolean feasible) { this.feasible = feasible; }

    public List<String> getFailedConstraints() { return failedConstraints; }
    public void setFailedConstraints(List<String> failedConstraints) { this.failedConstraints = failedConstraints; }

    public List<String> getFailedConstraintExplanations() { return failedConstraintExplanations; }
    public void setFailedConstraintExplanations(List<String> failedConstraintExplanations) { this.failedConstraintExplanations = failedConstraintExplanations; }

    public double getScore() { return score; }
    public void setScore(double score) { this.score = score; }

    public String getScoreExplanation() { return scoreExplanation; }
    public void setScoreExplanation(String scoreExplanation) { this.scoreExplanation = scoreExplanation; }

    public String getSelectionReason() { return selectionReason; }
    public void setSelectionReason(String selectionReason) { this.selectionReason = selectionReason; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }

    public PlanStatus getStatus() { return status; }
    public void setStatus(PlanStatus status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }

    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }

    public boolean isRevised() { return revised; }
    public void setRevised(boolean revised) { this.revised = revised; }

    public String getSupersedesPlanId() { return supersedesPlanId; }
    public void setSupersedesPlanId(String supersedesPlanId) { this.supersedesPlanId = supersedesPlanId; }

    public String getRevisionReason() { return revisionReason; }
    public void setRevisionReason(String revisionReason) { this.revisionReason = revisionReason; }
}

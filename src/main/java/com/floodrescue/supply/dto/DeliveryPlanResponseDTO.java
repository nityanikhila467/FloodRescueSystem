package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.enums.PlanApprovalStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO representing a multi-zone supply delivery plan with its stops, request allocations,
 * and multi-depot sourcing distribution.
 */
public class DeliveryPlanResponseDTO {

    private Long planId;
    private PlanApprovalStatus approvalStatus;
    private String routeSummary;
    private int totalPlannedStops;
    private double estimatedTotalDistanceKm;
    private double estimatedTravelTimeMinutes;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime approvedAt;
    private String approvedBy;
    private boolean hasShortage;
    private Long assignedVehicleId;
    private String assignedVehicleRegistration;
    private String assignedVehicleType;
    private List<DeliveryStopResponseDTO> stops = new ArrayList<>();
    private List<PlanDepotAllocationResponseDTO> depotAllocations = new ArrayList<>();
    private String selectionReason;
    private List<DeliveryPlanCandidateDTO> candidateEvaluations = new ArrayList<>();
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties({"splitPlans", "candidateEvaluations"})
    private List<DeliveryPlanResponseDTO> splitPlans = new ArrayList<>();
    private String splitGroupId;

    public DeliveryPlanResponseDTO() {
    }

    public DeliveryPlanResponseDTO(Long planId, PlanApprovalStatus approvalStatus, String routeSummary,
                                   int totalPlannedStops, double estimatedTotalDistanceKm,
                                   double estimatedTravelTimeMinutes, String notes,
                                   LocalDateTime createdAt, LocalDateTime approvedAt, String approvedBy,
                                   boolean hasShortage, List<DeliveryStopResponseDTO> stops,
                                   List<PlanDepotAllocationResponseDTO> depotAllocations) {
        this(planId, approvalStatus, routeSummary, totalPlannedStops, estimatedTotalDistanceKm,
                estimatedTravelTimeMinutes, notes, createdAt, approvedAt, approvedBy,
                hasShortage, null, null, null, stops, depotAllocations);
    }

    public DeliveryPlanResponseDTO(Long planId, PlanApprovalStatus approvalStatus, String routeSummary,
                                   int totalPlannedStops, double estimatedTotalDistanceKm,
                                   double estimatedTravelTimeMinutes, String notes,
                                   LocalDateTime createdAt, LocalDateTime approvedAt, String approvedBy,
                                   boolean hasShortage, Long assignedVehicleId,
                                   String assignedVehicleRegistration, String assignedVehicleType,
                                   List<DeliveryStopResponseDTO> stops,
                                   List<PlanDepotAllocationResponseDTO> depotAllocations) {
        this.planId = planId;
        this.approvalStatus = approvalStatus;
        this.routeSummary = routeSummary;
        this.totalPlannedStops = totalPlannedStops;
        this.estimatedTotalDistanceKm = estimatedTotalDistanceKm;
        this.estimatedTravelTimeMinutes = estimatedTravelTimeMinutes;
        this.notes = notes;
        this.createdAt = createdAt;
        this.approvedAt = approvedAt;
        this.approvedBy = approvedBy;
        this.hasShortage = hasShortage;
        this.assignedVehicleId = assignedVehicleId;
        this.assignedVehicleRegistration = assignedVehicleRegistration;
        this.assignedVehicleType = assignedVehicleType;
        this.stops = stops != null ? stops : new ArrayList<>();
        this.depotAllocations = depotAllocations != null ? depotAllocations : new ArrayList<>();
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
        this.approvalStatus = approvalStatus;
    }

    public String getRouteSummary() {
        return routeSummary;
    }

    public void setRouteSummary(String routeSummary) {
        this.routeSummary = routeSummary;
    }

    public int getTotalPlannedStops() {
        return totalPlannedStops;
    }

    public void setTotalPlannedStops(int totalPlannedStops) {
        this.totalPlannedStops = totalPlannedStops;
    }

    public double getEstimatedTotalDistanceKm() {
        return estimatedTotalDistanceKm;
    }

    public void setEstimatedTotalDistanceKm(double estimatedTotalDistanceKm) {
        this.estimatedTotalDistanceKm = estimatedTotalDistanceKm;
    }

    public double getEstimatedTravelTimeMinutes() {
        return estimatedTravelTimeMinutes;
    }

    public void setEstimatedTravelTimeMinutes(double estimatedTravelTimeMinutes) {
        this.estimatedTravelTimeMinutes = estimatedTravelTimeMinutes;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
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

    public boolean isHasShortage() {
        return hasShortage;
    }

    public void setHasShortage(boolean hasShortage) {
        this.hasShortage = hasShortage;
    }

    public Long getAssignedVehicleId() {
        return assignedVehicleId;
    }

    public void setAssignedVehicleId(Long assignedVehicleId) {
        this.assignedVehicleId = assignedVehicleId;
    }

    public String getAssignedVehicleRegistration() {
        return assignedVehicleRegistration;
    }

    public void setAssignedVehicleRegistration(String assignedVehicleRegistration) {
        this.assignedVehicleRegistration = assignedVehicleRegistration;
    }

    public String getAssignedVehicleType() {
        return assignedVehicleType;
    }

    public void setAssignedVehicleType(String assignedVehicleType) {
        this.assignedVehicleType = assignedVehicleType;
    }

    public List<DeliveryStopResponseDTO> getStops() {
        return stops;
    }

    public void setStops(List<DeliveryStopResponseDTO> stops) {
        this.stops = stops;
    }

    public List<PlanDepotAllocationResponseDTO> getDepotAllocations() {
        return depotAllocations;
    }

    public void setDepotAllocations(List<PlanDepotAllocationResponseDTO> depotAllocations) {
        this.depotAllocations = depotAllocations;
    }

    public String getSelectionReason() {
        return selectionReason;
    }

    public void setSelectionReason(String selectionReason) {
        this.selectionReason = selectionReason;
    }

    public List<DeliveryPlanCandidateDTO> getCandidateEvaluations() {
        return candidateEvaluations;
    }

    public void setCandidateEvaluations(List<DeliveryPlanCandidateDTO> candidateEvaluations) {
        this.candidateEvaluations = candidateEvaluations;
    }

    public List<DeliveryPlanResponseDTO> getSplitPlans() {
        return splitPlans;
    }

    public void setSplitPlans(List<DeliveryPlanResponseDTO> splitPlans) {
        this.splitPlans = splitPlans;
    }

    public String getSplitGroupId() {
        return splitGroupId;
    }

    public void setSplitGroupId(String splitGroupId) {
        this.splitGroupId = splitGroupId;
    }
}


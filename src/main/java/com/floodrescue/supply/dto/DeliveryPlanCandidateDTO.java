package com.floodrescue.supply.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO representing an evaluated candidate routing and sourcing strategy
 * for multi-zone supply delivery planning.
 */
public class DeliveryPlanCandidateDTO {

    private String candidateType; // "SINGLE_DEPOT", "SPLIT_MISSIONS", "MULTI_PICKUP_TOUR"
    private String name;
    private List<String> depotNames = new ArrayList<>();
    private String routeSummary;
    private double totalDistanceKm;
    private double totalTravelTimeMinutes;
    private int vehiclesNeeded = 1;
    private boolean feasible;
    private String rejectionReason;
    private boolean selected;
    private String selectionReason;

    public DeliveryPlanCandidateDTO() {
    }

    public DeliveryPlanCandidateDTO(String candidateType, String name, List<String> depotNames,
                                    String routeSummary, double totalDistanceKm,
                                    double totalTravelTimeMinutes, int vehiclesNeeded,
                                    boolean feasible, String rejectionReason) {
        this.candidateType = candidateType;
        this.name = name;
        this.depotNames = depotNames != null ? depotNames : new ArrayList<>();
        this.routeSummary = routeSummary;
        this.totalDistanceKm = totalDistanceKm;
        this.totalTravelTimeMinutes = totalTravelTimeMinutes;
        this.vehiclesNeeded = vehiclesNeeded;
        this.feasible = feasible;
        this.rejectionReason = rejectionReason;
        this.selected = false;
    }

    public String getCandidateType() {
        return candidateType;
    }

    public void setCandidateType(String candidateType) {
        this.candidateType = candidateType;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<String> getDepotNames() {
        return depotNames;
    }

    public void setDepotNames(List<String> depotNames) {
        this.depotNames = depotNames;
    }

    public String getRouteSummary() {
        return routeSummary;
    }

    public void setRouteSummary(String routeSummary) {
        this.routeSummary = routeSummary;
    }

    public double getTotalDistanceKm() {
        return totalDistanceKm;
    }

    public void setTotalDistanceKm(double totalDistanceKm) {
        this.totalDistanceKm = totalDistanceKm;
    }

    public double getTotalTravelTimeMinutes() {
        return totalTravelTimeMinutes;
    }

    public void setTotalTravelTimeMinutes(double totalTravelTimeMinutes) {
        this.totalTravelTimeMinutes = totalTravelTimeMinutes;
    }

    public int getVehiclesNeeded() {
        return vehiclesNeeded;
    }

    public void setVehiclesNeeded(int vehiclesNeeded) {
        this.vehiclesNeeded = vehiclesNeeded;
    }

    public boolean isFeasible() {
        return feasible;
    }

    public void setFeasible(boolean feasible) {
        this.feasible = feasible;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public boolean isSelected() {
        return selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    public String getSelectionReason() {
        return selectionReason;
    }

    public void setSelectionReason(String selectionReason) {
        this.selectionReason = selectionReason;
    }
}


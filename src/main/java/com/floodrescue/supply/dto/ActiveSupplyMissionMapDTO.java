package com.floodrescue.supply.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Dedicated read-only DTO representing an active supply delivery mission for visualization on the shared Operations Map.
 * Encapsulates the starting depot(s), ordered delivery stops, land-road Dijkstra waypoints,
 * direction progression, vehicle details, stop allocations, and current geometric vehicle marker position.
 */
public class ActiveSupplyMissionMapDTO {

    private Long missionId;
    private Long planId;
    private String deliveryStatus;
    private String assignedVehicleRegistration;
    private String assignedVehicleName;
    private String assignedVehicleType;
    private List<String> startDepotNames = new ArrayList<>();
    private List<String> startDepotNodeKeys = new ArrayList<>();
    private List<String> waypoints = new ArrayList<>();
    private String routeSummary;
    private double totalDistanceKm;
    private double totalTravelTimeMinutes;
    private int totalStops;
    private int deliveredStops;
    private int pendingStops;
    private int failedStops;
    private Integer currentStopSequence;
    private LocalDateTime dispatchTime;
    private String notes;
    private SupplyMapMarkerPositionDTO markerPosition;
    private List<ActiveSupplyStopMapDTO> stops = new ArrayList<>();

    public ActiveSupplyMissionMapDTO() {
    }

    public Long getMissionId() {
        return missionId;
    }

    public void setMissionId(Long missionId) {
        this.missionId = missionId;
    }

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
    }

    public String getDeliveryStatus() {
        return deliveryStatus;
    }

    public void setDeliveryStatus(String deliveryStatus) {
        this.deliveryStatus = deliveryStatus;
    }

    public String getAssignedVehicleRegistration() {
        return assignedVehicleRegistration;
    }

    public void setAssignedVehicleRegistration(String assignedVehicleRegistration) {
        this.assignedVehicleRegistration = assignedVehicleRegistration;
    }

    public String getAssignedVehicleName() {
        return assignedVehicleName;
    }

    public void setAssignedVehicleName(String assignedVehicleName) {
        this.assignedVehicleName = assignedVehicleName;
    }

    public String getAssignedVehicleType() {
        return assignedVehicleType;
    }

    public void setAssignedVehicleType(String assignedVehicleType) {
        this.assignedVehicleType = assignedVehicleType;
    }

    public List<String> getStartDepotNames() {
        return startDepotNames;
    }

    public void setStartDepotNames(List<String> startDepotNames) {
        this.startDepotNames = startDepotNames != null ? startDepotNames : new ArrayList<>();
    }

    public List<String> getStartDepotNodeKeys() {
        return startDepotNodeKeys;
    }

    public void setStartDepotNodeKeys(List<String> startDepotNodeKeys) {
        this.startDepotNodeKeys = startDepotNodeKeys != null ? startDepotNodeKeys : new ArrayList<>();
    }

    public List<String> getWaypoints() {
        return waypoints;
    }

    public void setWaypoints(List<String> waypoints) {
        this.waypoints = waypoints != null ? waypoints : new ArrayList<>();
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

    public int getTotalStops() {
        return totalStops;
    }

    public void setTotalStops(int totalStops) {
        this.totalStops = totalStops;
    }

    public int getDeliveredStops() {
        return deliveredStops;
    }

    public void setDeliveredStops(int deliveredStops) {
        this.deliveredStops = deliveredStops;
    }

    public int getPendingStops() {
        return pendingStops;
    }

    public void setPendingStops(int pendingStops) {
        this.pendingStops = pendingStops;
    }

    public int getFailedStops() {
        return failedStops;
    }

    public void setFailedStops(int failedStops) {
        this.failedStops = failedStops;
    }

    public Integer getCurrentStopSequence() {
        return currentStopSequence;
    }

    public void setCurrentStopSequence(Integer currentStopSequence) {
        this.currentStopSequence = currentStopSequence;
    }

    public LocalDateTime getDispatchTime() {
        return dispatchTime;
    }

    public void setDispatchTime(LocalDateTime dispatchTime) {
        this.dispatchTime = dispatchTime;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public SupplyMapMarkerPositionDTO getMarkerPosition() {
        return markerPosition;
    }

    public void setMarkerPosition(SupplyMapMarkerPositionDTO markerPosition) {
        this.markerPosition = markerPosition;
    }

    public List<ActiveSupplyStopMapDTO> getStops() {
        return stops;
    }

    public void setStops(List<ActiveSupplyStopMapDTO> stops) {
        this.stops = stops != null ? stops : new ArrayList<>();
    }
}


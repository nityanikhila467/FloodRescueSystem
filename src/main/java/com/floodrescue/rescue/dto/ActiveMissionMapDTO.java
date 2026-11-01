package com.floodrescue.rescue.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * REST transfer object representing an active rescue mission projected onto the Operations Map.
 * Provides route waypoints, start depot, real-time stage-dependent boat marker coordinates,
 * and dynamic replanning alert details.
 */
public class ActiveMissionMapDTO {

    private String missionId;
    private Long requestId;
    private String planId;
    private String status;
    private String stage;
    private String stageLabel;

    private String boatId;
    private String boatName;
    private String boatType;
    private String teamId;
    private String teamName;

    private String startDepot;
    private String originZone;
    private String destinationShelterId;
    private String destinationShelterName;

    private List<String> waypoints = new ArrayList<>();
    private double distanceKm;
    private double travelTimeMinutes;

    private MapMarkerPositionDTO markerPosition;

    private boolean blocked;
    private String blockageReason;

    // Alternative Revised Route (Requirement 5)
    private String revisedPlanId;
    private List<String> revisedWaypoints = new ArrayList<>();
    private String revisedShelterId;
    private String revisedShelterName;
    private Double revisedDistanceKm;
    private Double revisedTimeMinutes;

    public ActiveMissionMapDTO() {
    }

    public String getMissionId() {
        return missionId;
    }

    public void setMissionId(String missionId) {
        this.missionId = missionId;
    }

    public Long getRequestId() {
        return requestId;
    }

    public void setRequestId(Long requestId) {
        this.requestId = requestId;
    }

    public String getPlanId() {
        return planId;
    }

    public void setPlanId(String planId) {
        this.planId = planId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getStage() {
        return stage;
    }

    public void setStage(String stage) {
        this.stage = stage;
    }

    public String getStageLabel() {
        return stageLabel;
    }

    public void setStageLabel(String stageLabel) {
        this.stageLabel = stageLabel;
    }

    public String getBoatId() {
        return boatId;
    }

    public void setBoatId(String boatId) {
        this.boatId = boatId;
    }

    public String getBoatName() {
        return boatName;
    }

    public void setBoatName(String boatName) {
        this.boatName = boatName;
    }

    public String getBoatType() {
        return boatType;
    }

    public void setBoatType(String boatType) {
        this.boatType = boatType;
    }

    public String getTeamId() {
        return teamId;
    }

    public void setTeamId(String teamId) {
        this.teamId = teamId;
    }

    public String getTeamName() {
        return teamName;
    }

    public void setTeamName(String teamName) {
        this.teamName = teamName;
    }

    public String getStartDepot() {
        return startDepot;
    }

    public void setStartDepot(String startDepot) {
        this.startDepot = startDepot;
    }

    public String getOriginZone() {
        return originZone;
    }

    public void setOriginZone(String originZone) {
        this.originZone = originZone;
    }

    public String getDestinationShelterId() {
        return destinationShelterId;
    }

    public void setDestinationShelterId(String destinationShelterId) {
        this.destinationShelterId = destinationShelterId;
    }

    public String getDestinationShelterName() {
        return destinationShelterName;
    }

    public void setDestinationShelterName(String destinationShelterName) {
        this.destinationShelterName = destinationShelterName;
    }

    public List<String> getWaypoints() {
        return waypoints;
    }

    public void setWaypoints(List<String> waypoints) {
        this.waypoints = waypoints != null ? waypoints : new ArrayList<>();
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public void setDistanceKm(double distanceKm) {
        this.distanceKm = distanceKm;
    }

    public double getTravelTimeMinutes() {
        return travelTimeMinutes;
    }

    public void setTravelTimeMinutes(double travelTimeMinutes) {
        this.travelTimeMinutes = travelTimeMinutes;
    }

    public MapMarkerPositionDTO getMarkerPosition() {
        return markerPosition;
    }

    public void setMarkerPosition(MapMarkerPositionDTO markerPosition) {
        this.markerPosition = markerPosition;
    }

    public boolean isBlocked() {
        return blocked;
    }

    public void setBlocked(boolean blocked) {
        this.blocked = blocked;
    }

    public String getBlockageReason() {
        return blockageReason;
    }

    public void setBlockageReason(String blockageReason) {
        this.blockageReason = blockageReason;
    }

    public String getRevisedPlanId() {
        return revisedPlanId;
    }

    public void setRevisedPlanId(String revisedPlanId) {
        this.revisedPlanId = revisedPlanId;
    }

    public List<String> getRevisedWaypoints() {
        return revisedWaypoints;
    }

    public void setRevisedWaypoints(List<String> revisedWaypoints) {
        this.revisedWaypoints = revisedWaypoints != null ? revisedWaypoints : new ArrayList<>();
    }

    public String getRevisedShelterId() {
        return revisedShelterId;
    }

    public void setRevisedShelterId(String revisedShelterId) {
        this.revisedShelterId = revisedShelterId;
    }

    public String getRevisedShelterName() {
        return revisedShelterName;
    }

    public void setRevisedShelterName(String revisedShelterName) {
        this.revisedShelterName = revisedShelterName;
    }

    public Double getRevisedDistanceKm() {
        return revisedDistanceKm;
    }

    public void setRevisedDistanceKm(Double revisedDistanceKm) {
        this.revisedDistanceKm = revisedDistanceKm;
    }

    public Double getRevisedTimeMinutes() {
        return revisedTimeMinutes;
    }

    public void setRevisedTimeMinutes(Double revisedTimeMinutes) {
        this.revisedTimeMinutes = revisedTimeMinutes;
    }
}


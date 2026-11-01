package com.floodrescue.supply.dto;

/**
 * DTO representing an overland road segment in Person 3's simulated land transport network.
 */
public class RoadEdgeDTO {

    private String fromNode;
    private String toNode;
    private String roadName;
    private double distanceKm;
    private double travelTimeMinutes;
    private boolean blocked;
    private String note;

    public RoadEdgeDTO() {
    }

    public RoadEdgeDTO(String fromNode, String toNode, String roadName,
                       double distanceKm, double travelTimeMinutes, boolean blocked) {
        this.fromNode = fromNode;
        this.toNode = toNode;
        this.roadName = roadName;
        this.distanceKm = distanceKm;
        this.travelTimeMinutes = travelTimeMinutes;
        this.blocked = blocked;
        this.note = "DEMO SIMULATION: Overland road distance and travel time are simulated estimates.";
    }

    public String getFromNode() {
        return fromNode;
    }

    public void setFromNode(String fromNode) {
        this.fromNode = fromNode;
    }

    public String getToNode() {
        return toNode;
    }

    public void setToNode(String toNode) {
        this.toNode = toNode;
    }

    public String getRoadName() {
        return roadName;
    }

    public void setRoadName(String roadName) {
        this.roadName = roadName;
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

    public boolean isBlocked() {
        return blocked;
    }

    public void setBlocked(boolean blocked) {
        this.blocked = blocked;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}


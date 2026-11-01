package com.floodrescue.rescue.dto;

/**
 * REST transfer object representing a waterway connection corridor on the Operations Map.
 */
public class WaterwayMapEdgeDTO {

    private String edgeId;
    private String fromNode;
    private String toNode;
    private String fromLabel;
    private String toLabel;
    private double distanceKm;
    private double travelTimeMinutes;
    private boolean blocked;
    private String blockageReason;

    public WaterwayMapEdgeDTO() {
    }

    public WaterwayMapEdgeDTO(String edgeId, String fromNode, String toNode, String fromLabel,
                              String toLabel, double distanceKm, double travelTimeMinutes,
                              boolean blocked, String blockageReason) {
        this.edgeId = edgeId;
        this.fromNode = fromNode;
        this.toNode = toNode;
        this.fromLabel = fromLabel;
        this.toLabel = toLabel;
        this.distanceKm = distanceKm;
        this.travelTimeMinutes = travelTimeMinutes;
        this.blocked = blocked;
        this.blockageReason = blockageReason != null ? blockageReason : "";
    }

    public String getEdgeId() {
        return edgeId;
    }

    public void setEdgeId(String edgeId) {
        this.edgeId = edgeId;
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

    public String getFromLabel() {
        return fromLabel;
    }

    public void setFromLabel(String fromLabel) {
        this.fromLabel = fromLabel;
    }

    public String getToLabel() {
        return toLabel;
    }

    public void setToLabel(String toLabel) {
        this.toLabel = toLabel;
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

    public String getBlockageReason() {
        return blockageReason;
    }

    public void setBlockageReason(String blockageReason) {
        this.blockageReason = blockageReason;
    }
}


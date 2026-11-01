package com.floodrescue.supply.dto;

/**
 * DTO for dynamically blocking or unblocking an overland road segment.
 */
public class RoadBlockRequestDTO {

    private String fromNode;
    private String toNode;
    private boolean blocked = true;
    private String reason;

    public RoadBlockRequestDTO() {
    }

    public RoadBlockRequestDTO(String fromNode, String toNode, boolean blocked, String reason) {
        this.fromNode = fromNode;
        this.toNode = toNode;
        this.blocked = blocked;
        this.reason = reason;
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

    public boolean isBlocked() {
        return blocked;
    }

    public void setBlocked(boolean blocked) {
        this.blocked = blocked;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}


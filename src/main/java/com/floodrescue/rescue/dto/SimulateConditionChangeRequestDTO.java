package com.floodrescue.rescue.dto;

/**
 * DTO for simulating condition change events in the Rescue & Evacuation Operations Center.
 * Modelled for [DEMO DATA] scenario testing per SRS Phase 5 requirements.
 */
public class SimulateConditionChangeRequestDTO {

    private String eventId;
    private String eventType; // ROUTE_BLOCKED, SHELTER_CLOSED_OR_FULL, RESOURCE_UNAVAILABLE
    private String source;
    private String reason;
    private Long affectedRequestId;
    private String affectedMissionId;
    private String affectedPlanId;
    private String affectedResourceOrShelterId;
    private String affectedEdgeId;

    public SimulateConditionChangeRequestDTO() {
    }

    public SimulateConditionChangeRequestDTO(String eventId, String eventType, String source,
                                             String reason, Long affectedRequestId,
                                             String affectedMissionId, String affectedResourceOrShelterId,
                                             String affectedEdgeId) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.source = source;
        this.reason = reason;
        this.affectedRequestId = affectedRequestId;
        this.affectedMissionId = affectedMissionId;
        this.affectedResourceOrShelterId = affectedResourceOrShelterId;
        this.affectedEdgeId = affectedEdgeId;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Long getAffectedRequestId() {
        return affectedRequestId;
    }

    public void setAffectedRequestId(Long affectedRequestId) {
        this.affectedRequestId = affectedRequestId;
    }

    public String getAffectedMissionId() {
        return affectedMissionId;
    }

    public void setAffectedMissionId(String affectedMissionId) {
        this.affectedMissionId = affectedMissionId;
    }

    public String getAffectedPlanId() {
        return affectedPlanId;
    }

    public void setAffectedPlanId(String affectedPlanId) {
        this.affectedPlanId = affectedPlanId;
    }

    public String getAffectedResourceOrShelterId() {
        return affectedResourceOrShelterId;
    }

    public void setAffectedResourceOrShelterId(String affectedResourceOrShelterId) {
        this.affectedResourceOrShelterId = affectedResourceOrShelterId;
    }

    public String getAffectedEdgeId() {
        return affectedEdgeId;
    }

    public void setAffectedEdgeId(String affectedEdgeId) {
        this.affectedEdgeId = affectedEdgeId;
    }
}


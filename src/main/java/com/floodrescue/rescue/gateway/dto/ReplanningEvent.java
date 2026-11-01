package com.floodrescue.rescue.gateway.dto;

import java.time.LocalDateTime;

/**
 * Event notification delivered from the Special Cases module signaling environmental or operational changes.
 * Received with a source, timestamp, and reason per SRS requirements.
 */
public class ReplanningEvent {

    public enum EventType {
        ROUTE_BLOCKED,
        ROUTE_UNBLOCKED,
        SHELTER_CLOSED_OR_FULL,
        WATER_LEVEL_SURGE,
        RESOURCE_FAILED_OR_LOST,
        NEW_CRITICAL_INCIDENT,
        EXPLICIT_REPLAN_REQUEST
    }

    private final String eventId;
    private final EventType eventType;
    private final String source;
    private final Long affectedRequestId;
    private final String affectedMissionId;
    private final String affectedPlanId;
    private final String affectedResourceOrShelterId;
    private final String affectedEdgeId;
    private final String description;
    private final LocalDateTime timestamp;

    public ReplanningEvent(String eventId, EventType eventType, Long affectedRequestId,
                           String affectedMissionId, String affectedResourceOrShelterId,
                           String description) {
        this(eventId, eventType, "[DEMO DATA] SPECIAL_CASES_MODULE", affectedRequestId,
                affectedMissionId, null, affectedResourceOrShelterId, null, description, LocalDateTime.now());
    }

    public ReplanningEvent(String eventId, EventType eventType, String source,
                           Long affectedRequestId, String affectedMissionId,
                           String affectedPlanId, String affectedResourceOrShelterId,
                           String affectedEdgeId, String description,
                           LocalDateTime timestamp) {
        this.eventId = eventId != null ? eventId : "EVT-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        this.eventType = eventType;
        this.source = source != null ? source : "[DEMO DATA] SPECIAL_CASES_MODULE";
        this.affectedRequestId = affectedRequestId;
        this.affectedMissionId = affectedMissionId;
        this.affectedPlanId = affectedPlanId;
        this.affectedResourceOrShelterId = affectedResourceOrShelterId;
        this.affectedEdgeId = affectedEdgeId;
        this.description = description != null ? description : "Dynamic operational condition change";
        this.timestamp = timestamp != null ? timestamp : LocalDateTime.now();
    }

    public String getEventId() {
        return eventId;
    }

    public EventType getEventType() {
        return eventType;
    }

    public String getSource() {
        return source;
    }

    public Long getAffectedRequestId() {
        return affectedRequestId;
    }

    public String getAffectedMissionId() {
        return affectedMissionId;
    }

    public String getAffectedPlanId() {
        return affectedPlanId;
    }

    public String getAffectedResourceOrShelterId() {
        return affectedResourceOrShelterId;
    }

    public String getAffectedEdgeId() {
        return affectedEdgeId;
    }

    public String getDescription() {
        return description;
    }

    public String getReason() {
        return description;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    @Override
    public String toString() {
        return String.format("ReplanningEvent[%s - %s: %s (Source: %s, Req: %s, Mission: %s, Time: %s)]",
                eventId, eventType, description, source, affectedRequestId, affectedMissionId, timestamp);
    }
}

package com.floodrescue.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Request History Event JPA Entity for audit trail and tracking transitions.
 * Reference: SRS Section 3.1 (F13, F14), Section 3.3 (U4), Master Prompt Section 9
 */
@Entity
@Table(name = "request_history")
public class RequestEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "event_id")
    private Long eventId;

    @Column(name = "request_id", nullable = false)
    private Long requestId;

    @Column(name = "correlation_id", length = 50)
    private String correlationId;

    @Column(name = "action", nullable = false, length = 50)
    private String action;

    @Column(name = "old_status", length = 30)
    private String oldStatus;

    @Column(name = "new_status", length = 30)
    private String newStatus;

    @Column(name = "actor", nullable = false, length = 100)
    private String actor = "SYSTEM";

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "event_timestamp", nullable = false)
    private LocalDateTime eventTimestamp;

    public RequestEvent() {
    }

    public RequestEvent(Long requestId, String action, String oldStatus, String newStatus, String actor, String details) {
        this.requestId = requestId;
        this.action = action;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.actor = actor != null ? actor : "SYSTEM";
        this.details = details;
        this.eventTimestamp = LocalDateTime.now();
    }

    public RequestEvent(Long requestId, String correlationId, String action, String oldStatus, String newStatus, String actor, String details) {
        this.requestId = requestId;
        this.correlationId = correlationId;
        this.action = action;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.actor = actor != null ? actor : "SYSTEM";
        this.details = details;
        this.eventTimestamp = LocalDateTime.now();
    }

    @PrePersist
    protected void onCreate() {
        if (this.eventTimestamp == null) {
            this.eventTimestamp = LocalDateTime.now();
        }
        if (this.actor == null) {
            this.actor = "SYSTEM";
        }
    }

    public Long getEventId() {
        return eventId;
    }

    public void setEventId(Long eventId) {
        this.eventId = eventId;
    }

    public Long getRequestId() {
        return requestId;
    }

    public void setRequestId(Long requestId) {
        this.requestId = requestId;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getOldStatus() {
        return oldStatus;
    }

    public void setOldStatus(String oldStatus) {
        this.oldStatus = oldStatus;
    }

    public String getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(String newStatus) {
        this.newStatus = newStatus;
    }

    public String getActor() {
        return actor;
    }

    public void setActor(String actor) {
        this.actor = actor;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public LocalDateTime getEventTimestamp() {
        return eventTimestamp;
    }

    public void setEventTimestamp(LocalDateTime eventTimestamp) {
        this.eventTimestamp = eventTimestamp;
    }

    @Override
    public String toString() {
        return "RequestEvent{" +
                "eventId=" + eventId +
                ", requestId=" + requestId +
                ", correlationId='" + correlationId + '\'' +
                ", action='" + action + '\'' +
                ", oldStatus='" + oldStatus + '\'' +
                ", newStatus='" + newStatus + '\'' +
                ", actor='" + actor + '\'' +
                ", details='" + details + '\'' +
                ", eventTimestamp=" + eventTimestamp +
                '}';
    }
}

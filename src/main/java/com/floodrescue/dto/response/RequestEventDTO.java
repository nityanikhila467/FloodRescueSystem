package com.floodrescue.dto.response;

import com.floodrescue.model.RequestEvent;

import java.time.LocalDateTime;

/**
 * Response DTO representing an audit trail lifecycle event for an emergency request.
 */
public class RequestEventDTO {

    private Long eventId;
    private Long requestId;
    private String correlationId;
    private String action;
    private String oldStatus;
    private String newStatus;
    private String actor;
    private String details;
    private LocalDateTime eventTimestamp;

    public RequestEventDTO() {
    }

    public RequestEventDTO(Long eventId, Long requestId, String correlationId, String action,
                          String oldStatus, String newStatus, String actor, String details,
                          LocalDateTime eventTimestamp) {
        this.eventId = eventId;
        this.requestId = requestId;
        this.correlationId = correlationId;
        this.action = action;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.actor = actor;
        this.details = details;
        this.eventTimestamp = eventTimestamp;
    }

    /**
     * Factory mapper converting a RequestEvent JPA entity to its REST response DTO.
     */
    public static RequestEventDTO fromEntity(RequestEvent event) {
        if (event == null) {
            return null;
        }
        return new RequestEventDTO(
                event.getEventId(),
                event.getRequestId(),
                event.getCorrelationId(),
                event.getAction(),
                event.getOldStatus(),
                event.getNewStatus(),
                event.getActor(),
                event.getDetails(),
                event.getEventTimestamp()
        );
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
}

package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.model.DeliveryAuditLog;

import java.time.LocalDateTime;

/**
 * Response DTO representing an entry in the relief delivery audit log.
 */
public class DeliveryAuditLogResponseDTO {

    private Long auditId;
    private Long oldPlanId;
    private Long newPlanId;
    private String action;
    private String reason;
    private String actor;
    private LocalDateTime timestamp;
    private String details;

    public DeliveryAuditLogResponseDTO() {
    }

    public DeliveryAuditLogResponseDTO(Long auditId, Long oldPlanId, Long newPlanId,
                                       String action, String reason, String actor,
                                       LocalDateTime timestamp, String details) {
        this.auditId = auditId;
        this.oldPlanId = oldPlanId;
        this.newPlanId = newPlanId;
        this.action = action;
        this.reason = reason;
        this.actor = actor;
        this.timestamp = timestamp;
        this.details = details;
    }

    public static DeliveryAuditLogResponseDTO fromEntity(DeliveryAuditLog entity) {
        if (entity == null) return null;
        return new DeliveryAuditLogResponseDTO(
                entity.getAuditId(),
                entity.getOldPlanId(),
                entity.getNewPlanId(),
                entity.getAction(),
                entity.getReason(),
                entity.getActor(),
                entity.getTimestamp(),
                entity.getDetails()
        );
    }

    public Long getAuditId() {
        return auditId;
    }

    public void setAuditId(Long auditId) {
        this.auditId = auditId;
    }

    public Long getOldPlanId() {
        return oldPlanId;
    }

    public void setOldPlanId(Long oldPlanId) {
        this.oldPlanId = oldPlanId;
    }

    public Long getNewPlanId() {
        return newPlanId;
    }

    public void setNewPlanId(Long newPlanId) {
        this.newPlanId = newPlanId;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getActor() {
        return actor;
    }

    public void setActor(String actor) {
        this.actor = actor;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }
}


package com.floodrescue.supply.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Immutable audit entity recording supply delivery plan lifecycle decisions,
 * plan rejection and manual replacement events, and officer authorizations.
 */
@Entity
@Table(name = "delivery_audit_logs")
public class DeliveryAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "audit_id")
    private Long auditId;

    @Column(name = "old_plan_id")
    private Long oldPlanId;

    @Column(name = "new_plan_id")
    private Long newPlanId;

    @Column(name = "action", nullable = false, length = 60)
    private String action;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "actor", nullable = false, length = 100)
    private String actor = "LOGISTICS_OFFICER";

    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    public DeliveryAuditLog() {
    }

    public DeliveryAuditLog(Long oldPlanId, Long newPlanId, String action,
                            String reason, String actor, String details) {
        this.oldPlanId = oldPlanId;
        this.newPlanId = newPlanId;
        this.action = action != null ? action : "PLAN_ACTION";
        this.reason = reason;
        this.actor = actor != null && !actor.trim().isEmpty() ? actor.trim() : "LOGISTICS_OFFICER";
        this.details = details;
        this.timestamp = LocalDateTime.now();
    }

    @PrePersist
    protected void onCreate() {
        if (this.timestamp == null) {
            this.timestamp = LocalDateTime.now();
        }
        if (this.actor == null || this.actor.trim().isEmpty()) {
            this.actor = "LOGISTICS_OFFICER";
        }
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


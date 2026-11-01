package com.floodrescue.rescue.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * Result DTO returned following dynamic condition changes and automated replanning.
 */
public class DynamicReplanningResultDTO {

    private String eventId;
    private boolean processed;
    private boolean duplicate;
    private String eventType;
    private String source;
    private String reason;

    private List<String> expiredPlanIds = new ArrayList<>();
    private List<String> blockedMissionIds = new ArrayList<>();
    private RescuePlanDTO revisedPlan;
    private boolean noFeasiblePlan;
    private String noFeasibleReason;
    private String message;

    public DynamicReplanningResultDTO() {
    }

    public static DynamicReplanningResultDTO duplicate(String eventId) {
        DynamicReplanningResultDTO dto = new DynamicReplanningResultDTO();
        dto.eventId = eventId;
        dto.processed = false;
        dto.duplicate = true;
        dto.message = "Duplicate condition event detected; skipped re-processing.";
        return dto;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public boolean isProcessed() {
        return processed;
    }

    public void setProcessed(boolean processed) {
        this.processed = processed;
    }

    public boolean isDuplicate() {
        return duplicate;
    }

    public void setDuplicate(boolean duplicate) {
        this.duplicate = duplicate;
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

    public List<String> getExpiredPlanIds() {
        return expiredPlanIds;
    }

    public void setExpiredPlanIds(List<String> expiredPlanIds) {
        this.expiredPlanIds = expiredPlanIds != null ? expiredPlanIds : new ArrayList<>();
    }

    public List<String> getBlockedMissionIds() {
        return blockedMissionIds;
    }

    public void setBlockedMissionIds(List<String> blockedMissionIds) {
        this.blockedMissionIds = blockedMissionIds != null ? blockedMissionIds : new ArrayList<>();
    }

    public RescuePlanDTO getRevisedPlan() {
        return revisedPlan;
    }

    public void setRevisedPlan(RescuePlanDTO revisedPlan) {
        this.revisedPlan = revisedPlan;
    }

    public boolean isNoFeasiblePlan() {
        return noFeasiblePlan;
    }

    public void setNoFeasiblePlan(boolean noFeasiblePlan) {
        this.noFeasiblePlan = noFeasiblePlan;
    }

    public String getNoFeasibleReason() {
        return noFeasibleReason;
    }

    public void setNoFeasibleReason(String noFeasibleReason) {
        this.noFeasibleReason = noFeasibleReason;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}


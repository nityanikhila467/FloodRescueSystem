package com.floodrescue.supply.dto;

/**
 * Request payload for rejecting a draft supply delivery plan.
 */
public class PlanRejectionRequestDTO {

    private String reason;
    private String officerName;

    public PlanRejectionRequestDTO() {
    }

    public PlanRejectionRequestDTO(String reason, String officerName) {
        this.reason = reason;
        this.officerName = officerName;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getOfficerName() {
        return officerName;
    }

    public void setOfficerName(String officerName) {
        this.officerName = officerName;
    }
}


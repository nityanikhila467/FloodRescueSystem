package com.floodrescue.supply.dto;

/**
 * Request payload for approving a draft supply delivery plan.
 */
public class PlanApprovalRequestDTO {

    private String officerName;

    public PlanApprovalRequestDTO() {
    }

    public PlanApprovalRequestDTO(String officerName) {
        this.officerName = officerName;
    }

    public String getOfficerName() {
        return officerName;
    }

    public void setOfficerName(String officerName) {
        this.officerName = officerName;
    }
}


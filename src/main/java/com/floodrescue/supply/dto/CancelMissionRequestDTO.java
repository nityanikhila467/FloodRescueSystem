package com.floodrescue.supply.dto;

/**
 * Request DTO for cancelling an active or dispatched DeliveryMission with a mandatory reason.
 */
public class CancelMissionRequestDTO {

    private String reason;
    private String officerName;

    public CancelMissionRequestDTO() {
    }

    public CancelMissionRequestDTO(String reason, String officerName) {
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


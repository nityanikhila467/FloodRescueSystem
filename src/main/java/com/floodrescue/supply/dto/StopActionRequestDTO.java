package com.floodrescue.supply.dto;

/**
 * Request DTO for executing actions on an individual delivery stop (e.g. arrive, mark-delivered, mark-failed).
 */
public class StopActionRequestDTO {

    private String officerName;
    private String reason;

    public StopActionRequestDTO() {
    }

    public StopActionRequestDTO(String officerName, String reason) {
        this.officerName = officerName;
        this.reason = reason;
    }

    public String getOfficerName() {
        return officerName;
    }

    public void setOfficerName(String officerName) {
        this.officerName = officerName;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}


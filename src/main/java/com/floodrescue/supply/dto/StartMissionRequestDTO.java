package com.floodrescue.supply.dto;

/**
 * Request DTO for starting active transit/execution of a dispatched DeliveryMission.
 */
public class StartMissionRequestDTO {

    private String officerName;

    public StartMissionRequestDTO() {
    }

    public StartMissionRequestDTO(String officerName) {
        this.officerName = officerName;
    }

    public String getOfficerName() {
        return officerName;
    }

    public void setOfficerName(String officerName) {
        this.officerName = officerName;
    }
}


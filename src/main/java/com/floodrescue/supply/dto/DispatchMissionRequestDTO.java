package com.floodrescue.supply.dto;

/**
 * Request DTO for deliberately dispatching an approved DeliveryPlan as a DeliveryMission.
 */
public class DispatchMissionRequestDTO {

    private String officerName;
    private String notes;

    public DispatchMissionRequestDTO() {
    }

    public DispatchMissionRequestDTO(String officerName, String notes) {
        this.officerName = officerName;
        this.notes = notes;
    }

    public String getOfficerName() {
        return officerName;
    }

    public void setOfficerName(String officerName) {
        this.officerName = officerName;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}


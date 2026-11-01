package com.floodrescue.supply.dto;

/**
 * DTO for requesting vehicle assignment to an approved DeliveryPlan.
 */
public class AssignVehicleRequestDTO {

    private Long vehicleId;
    private String officerName;
    private String notes;

    public AssignVehicleRequestDTO() {
    }

    public AssignVehicleRequestDTO(Long vehicleId, String officerName) {
        this(vehicleId, officerName, null);
    }

    public AssignVehicleRequestDTO(Long vehicleId, String officerName, String notes) {
        this.vehicleId = vehicleId;
        this.officerName = officerName;
        this.notes = notes;
    }

    public Long getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(Long vehicleId) {
        this.vehicleId = vehicleId;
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


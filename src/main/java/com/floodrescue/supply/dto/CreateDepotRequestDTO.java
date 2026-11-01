package com.floodrescue.supply.dto;

/**
 * Request DTO for creating / registering a new relief supply depot.
 */
public class CreateDepotRequestDTO {

    private String depotName;
    private String address;
    private Integer zoneId;
    private Boolean active = true;

    public CreateDepotRequestDTO() {
    }

    public CreateDepotRequestDTO(String depotName, String address, Integer zoneId) {
        this(depotName, address, zoneId, true);
    }

    public CreateDepotRequestDTO(String depotName, String address, Integer zoneId, Boolean active) {
        this.depotName = depotName;
        this.address = address;
        this.zoneId = zoneId;
        this.active = active != null ? active : true;
    }

    public String getDepotName() {
        return depotName;
    }

    public void setDepotName(String depotName) {
        this.depotName = depotName;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public Integer getZoneId() {
        return zoneId;
    }

    public void setZoneId(Integer zoneId) {
        this.zoneId = zoneId;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active != null ? active : true;
    }
}

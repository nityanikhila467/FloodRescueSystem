package com.floodrescue.supply.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * Request payload for rejecting an existing delivery plan and manually configuring
 * a replacement draft plan.
 */
public class RejectAndCreatePlanRequestDTO {

    @JsonProperty("reason")
    private String reason;

    @JsonProperty("officerName")
    @JsonAlias({"officer", "actor"})
    private String officerName;

    @JsonProperty("startDepotId")
    @JsonAlias({"depotId", "sourceDepotId", "startDepot"})
    private Long startDepotId;

    @JsonProperty("notes")
    @JsonAlias({"rejectionNotes", "manualNotes"})
    private String notes;

    @JsonProperty("stops")
    private List<ManualDeliveryStopDTO> stops = new ArrayList<>();

    public RejectAndCreatePlanRequestDTO() {
    }

    public RejectAndCreatePlanRequestDTO(String reason, String officerName, Long startDepotId,
                                        List<ManualDeliveryStopDTO> stops, String notes) {
        this.reason = reason;
        this.officerName = officerName;
        this.startDepotId = startDepotId;
        this.stops = stops != null ? stops : new ArrayList<>();
        this.notes = notes;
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

    public Long getStartDepotId() {
        return startDepotId;
    }

    public void setStartDepotId(Long startDepotId) {
        this.startDepotId = startDepotId;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public List<ManualDeliveryStopDTO> getStops() {
        return stops;
    }

    public void setStops(List<ManualDeliveryStopDTO> stops) {
        this.stops = stops;
    }
}


package com.floodrescue.supply.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * Payload representing an ordered delivery stop in a manual delivery plan.
 */
public class ManualDeliveryStopDTO {

    @JsonProperty("stopSequence")
    @JsonAlias({"sequence", "seq", "order"})
    private Integer stopSequence;

    @JsonProperty("zoneId")
    @JsonAlias({"targetZoneId", "zone_id", "destinationZoneId"})
    private Integer zoneId;

    @JsonProperty("notes")
    private String notes;

    @JsonProperty("allocations")
    @JsonAlias({"demands", "items"})
    private List<ManualStopAllocationDTO> allocations = new ArrayList<>();

    public ManualDeliveryStopDTO() {
    }

    public ManualDeliveryStopDTO(Integer stopSequence, Integer zoneId, List<ManualStopAllocationDTO> allocations) {
        this.stopSequence = stopSequence;
        this.zoneId = zoneId;
        this.allocations = allocations != null ? allocations : new ArrayList<>();
    }

    public ManualDeliveryStopDTO(Integer stopSequence, Integer zoneId, String notes, List<ManualStopAllocationDTO> allocations) {
        this.stopSequence = stopSequence;
        this.zoneId = zoneId;
        this.notes = notes;
        this.allocations = allocations != null ? allocations : new ArrayList<>();
    }

    public Integer getStopSequence() {
        return stopSequence;
    }

    public void setStopSequence(Integer stopSequence) {
        this.stopSequence = stopSequence;
    }

    public Integer getZoneId() {
        return zoneId;
    }

    public void setZoneId(Integer zoneId) {
        this.zoneId = zoneId;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public List<ManualStopAllocationDTO> getAllocations() {
        return allocations;
    }

    public void setAllocations(List<ManualStopAllocationDTO> allocations) {
        this.allocations = allocations;
    }
}


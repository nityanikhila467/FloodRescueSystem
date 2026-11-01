package com.floodrescue.supply.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * Request payload for creating a draft multi-zone supply delivery plan.
 */
public class CreateDeliveryPlanRequestDTO {

    private List<Long> requestIds = new ArrayList<>();
    private String notes;
    private Long startDepotId;

    public CreateDeliveryPlanRequestDTO() {
    }

    public CreateDeliveryPlanRequestDTO(List<Long> requestIds, String notes) {
        this.requestIds = requestIds != null ? requestIds : new ArrayList<>();
        this.notes = notes;
    }

    public CreateDeliveryPlanRequestDTO(List<Long> requestIds, String notes, Long startDepotId) {
        this.requestIds = requestIds != null ? requestIds : new ArrayList<>();
        this.notes = notes;
        this.startDepotId = startDepotId;
    }

    public Long getStartDepotId() {
        return startDepotId;
    }

    public void setStartDepotId(Long startDepotId) {
        this.startDepotId = startDepotId;
    }

    public List<Long> getRequestIds() {
        return requestIds;
    }

    public void setRequestIds(List<Long> requestIds) {
        this.requestIds = requestIds;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}


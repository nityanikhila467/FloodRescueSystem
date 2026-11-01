package com.floodrescue.supply.dto;

import com.floodrescue.supply.domain.enums.DeliveryStopStatus;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO representing an individual stop in a multi-zone supply delivery plan.
 */
public class DeliveryStopResponseDTO {

    private Long stopId;
    private Long planId;
    private int stopSequence;
    private Integer zoneId;
    private String zoneName;
    private DeliveryStopStatus status;
    private java.time.LocalDateTime actualArrivalTime;
    private String notes;
    private List<StopAllocationResponseDTO> allocations = new ArrayList<>();
    private List<DeliveryRecordResponseDTO> records = new ArrayList<>();

    public DeliveryStopResponseDTO() {
    }

    public DeliveryStopResponseDTO(Long stopId, int stopSequence, Integer zoneId, String zoneName,
                                   DeliveryStopStatus status, String notes,
                                   List<StopAllocationResponseDTO> allocations) {
        this.stopId = stopId;
        this.stopSequence = stopSequence;
        this.zoneId = zoneId;
        this.zoneName = zoneName;
        this.status = status;
        this.notes = notes;
        this.allocations = allocations != null ? allocations : new ArrayList<>();
    }

    public Long getStopId() {
        return stopId;
    }

    public void setStopId(Long stopId) {
        this.stopId = stopId;
    }

    public int getStopSequence() {
        return stopSequence;
    }

    public void setStopSequence(int stopSequence) {
        this.stopSequence = stopSequence;
    }

    public Integer getZoneId() {
        return zoneId;
    }

    public void setZoneId(Integer zoneId) {
        this.zoneId = zoneId;
    }

    public String getZoneName() {
        return zoneName;
    }

    public void setZoneName(String zoneName) {
        this.zoneName = zoneName;
    }

    public DeliveryStopStatus getStatus() {
        return status;
    }

    public void setStatus(DeliveryStopStatus status) {
        this.status = status;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
    }

    public java.time.LocalDateTime getActualArrivalTime() {
        return actualArrivalTime;
    }

    public void setActualArrivalTime(java.time.LocalDateTime actualArrivalTime) {
        this.actualArrivalTime = actualArrivalTime;
    }

    public List<DeliveryRecordResponseDTO> getRecords() {
        return records;
    }

    public void setRecords(List<DeliveryRecordResponseDTO> records) {
        this.records = records != null ? records : new ArrayList<>();
    }

    public List<StopAllocationResponseDTO> getAllocations() {
        return allocations;
    }

    public void setAllocations(List<StopAllocationResponseDTO> allocations) {
        this.allocations = allocations;
    }
}


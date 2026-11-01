package com.floodrescue.supply.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Response DTO representing an operational DeliveryMission execution state.
 */
public class DeliveryMissionResponseDTO {

    private Long missionId;
    private Long planId;
    private String deliveryStatus;
    private LocalDateTime dispatchTime;
    private LocalDateTime completionTime;
    private String notes;
    private Long assignedVehicleId;
    private String assignedVehicleRegistration;
    private String assignedVehicleType;
    private int totalStops;
    private int deliveredStops;
    private int failedStops;
    private int pendingStops;
    private int recordsCount;
    private List<DeliveryStopResponseDTO> stops = new ArrayList<>();

    public DeliveryMissionResponseDTO() {
    }

    public DeliveryMissionResponseDTO(Long missionId, Long planId, String deliveryStatus,
                                     LocalDateTime dispatchTime, LocalDateTime completionTime,
                                     String notes, Long assignedVehicleId,
                                     String assignedVehicleRegistration, String assignedVehicleType,
                                     int totalStops, int deliveredStops, int failedStops,
                                     int pendingStops, int recordsCount,
                                     List<DeliveryStopResponseDTO> stops) {
        this.missionId = missionId;
        this.planId = planId;
        this.deliveryStatus = deliveryStatus;
        this.dispatchTime = dispatchTime;
        this.completionTime = completionTime;
        this.notes = notes;
        this.assignedVehicleId = assignedVehicleId;
        this.assignedVehicleRegistration = assignedVehicleRegistration;
        this.assignedVehicleType = assignedVehicleType;
        this.totalStops = totalStops;
        this.deliveredStops = deliveredStops;
        this.failedStops = failedStops;
        this.pendingStops = pendingStops;
        this.recordsCount = recordsCount;
        this.stops = stops != null ? stops : new ArrayList<>();
    }

    public Long getMissionId() {
        return missionId;
    }

    public void setMissionId(Long missionId) {
        this.missionId = missionId;
    }

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
    }

    public String getDeliveryStatus() {
        return deliveryStatus;
    }

    public void setDeliveryStatus(String deliveryStatus) {
        this.deliveryStatus = deliveryStatus;
    }

    public LocalDateTime getDispatchTime() {
        return dispatchTime;
    }

    public void setDispatchTime(LocalDateTime dispatchTime) {
        this.dispatchTime = dispatchTime;
    }

    public LocalDateTime getCompletionTime() {
        return completionTime;
    }

    public void setCompletionTime(LocalDateTime completionTime) {
        this.completionTime = completionTime;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Long getAssignedVehicleId() {
        return assignedVehicleId;
    }

    public void setAssignedVehicleId(Long assignedVehicleId) {
        this.assignedVehicleId = assignedVehicleId;
    }

    public String getAssignedVehicleRegistration() {
        return assignedVehicleRegistration;
    }

    public void setAssignedVehicleRegistration(String assignedVehicleRegistration) {
        this.assignedVehicleRegistration = assignedVehicleRegistration;
    }

    public String getAssignedVehicleType() {
        return assignedVehicleType;
    }

    public void setAssignedVehicleType(String assignedVehicleType) {
        this.assignedVehicleType = assignedVehicleType;
    }

    public int getTotalStops() {
        return totalStops;
    }

    public void setTotalStops(int totalStops) {
        this.totalStops = totalStops;
    }

    public int getDeliveredStops() {
        return deliveredStops;
    }

    public void setDeliveredStops(int deliveredStops) {
        this.deliveredStops = deliveredStops;
    }

    public int getFailedStops() {
        return failedStops;
    }

    public void setFailedStops(int failedStops) {
        this.failedStops = failedStops;
    }

    public int getPendingStops() {
        return pendingStops;
    }

    public void setPendingStops(int pendingStops) {
        this.pendingStops = pendingStops;
    }

    public int getRecordsCount() {
        return recordsCount;
    }

    public void setRecordsCount(int recordsCount) {
        this.recordsCount = recordsCount;
    }

    public List<DeliveryStopResponseDTO> getStops() {
        return stops;
    }

    public void setStops(List<DeliveryStopResponseDTO> stops) {
        this.stops = stops;
    }
}


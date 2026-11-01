package com.floodrescue.rescue.dto;

import com.floodrescue.rescue.domain.enums.MissionStage;
import com.floodrescue.rescue.domain.enums.MissionStatus;
import com.floodrescue.rescue.domain.model.EvacuationRecord;
import com.floodrescue.rescue.domain.model.RescueMission;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * REST transfer object representing an active or completed operational rescue mission.
 */
public class RescueMissionDTO {

    private String missionId;
    private String planId;
    private Long requestId;
    private String correlationId;

    private MissionStatus status;
    private MissionStage currentStage;
    private String currentStageLabel;

    private Map<String, LocalDateTime> stageTimestamps;
    private List<String> operationalLog;

    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    private String failureOrBlockReason;

    private List<EvacuationRecordDTO> evacuationRecords;
    private int totalPeopleDelivered;
    private int totalPeopleRemaining;

    public RescueMissionDTO() {
    }

    public static RescueMissionDTO fromDomain(RescueMission mission, List<EvacuationRecord> records) {
        if (mission == null) return null;

        RescueMissionDTO dto = new RescueMissionDTO();
        dto.missionId = mission.getMissionId();
        dto.planId = mission.getPlanId();
        dto.requestId = mission.getRequestId();
        dto.correlationId = mission.getCorrelationId();
        dto.status = mission.getStatus();
        dto.currentStage = mission.getCurrentStage();
        dto.currentStageLabel = mission.getCurrentStage() != null
                ? mission.getCurrentStage().getDisplayLabel()
                : "Plan Approved";

        Map<String, LocalDateTime> stamps = new LinkedHashMap<>();
        if (mission.getStageTimestamps() != null) {
            mission.getStageTimestamps().forEach((k, v) -> stamps.put(k.name(), v));
        }
        dto.stageTimestamps = stamps;

        dto.operationalLog = mission.getOperationalLog() != null
                ? new ArrayList<>(mission.getOperationalLog())
                : Collections.emptyList();

        dto.createdAt = mission.getCreatedAt();
        dto.completedAt = mission.getCompletedAt();
        dto.failureOrBlockReason = mission.getFailureOrBlockReason();

        List<EvacuationRecordDTO> recordDTOs = new ArrayList<>();
        int delivered = 0;
        int remaining = 0;
        if (records != null && !records.isEmpty()) {
            for (EvacuationRecord r : records) {
                recordDTOs.add(EvacuationRecordDTO.fromDomain(r));
                delivered += r.getPeopleDelivered();
            }
            // Take the latest record's remaining count
            remaining = records.get(records.size() - 1).getPeopleRemaining();
        }
        dto.evacuationRecords = recordDTOs;
        dto.totalPeopleDelivered = delivered;
        dto.totalPeopleRemaining = remaining;

        return dto;
    }

    public String getMissionId() { return missionId; }
    public void setMissionId(String missionId) { this.missionId = missionId; }

    public String getPlanId() { return planId; }
    public void setPlanId(String planId) { this.planId = planId; }

    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }

    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }

    public MissionStatus getStatus() { return status; }
    public void setStatus(MissionStatus status) { this.status = status; }

    public MissionStage getCurrentStage() { return currentStage; }
    public void setCurrentStage(MissionStage currentStage) { this.currentStage = currentStage; }

    public String getCurrentStageLabel() { return currentStageLabel; }
    public void setCurrentStageLabel(String currentStageLabel) { this.currentStageLabel = currentStageLabel; }

    public Map<String, LocalDateTime> getStageTimestamps() { return stageTimestamps; }
    public void setStageTimestamps(Map<String, LocalDateTime> stageTimestamps) { this.stageTimestamps = stageTimestamps; }

    public List<String> getOperationalLog() { return operationalLog; }
    public void setOperationalLog(List<String> operationalLog) { this.operationalLog = operationalLog; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    public String getFailureOrBlockReason() { return failureOrBlockReason; }
    public void setFailureOrBlockReason(String failureOrBlockReason) { this.failureOrBlockReason = failureOrBlockReason; }

    public List<EvacuationRecordDTO> getEvacuationRecords() { return evacuationRecords; }
    public void setEvacuationRecords(List<EvacuationRecordDTO> evacuationRecords) { this.evacuationRecords = evacuationRecords; }

    public int getTotalPeopleDelivered() { return totalPeopleDelivered; }
    public void setTotalPeopleDelivered(int totalPeopleDelivered) { this.totalPeopleDelivered = totalPeopleDelivered; }

    public int getTotalPeopleRemaining() { return totalPeopleRemaining; }
    public void setTotalPeopleRemaining(int totalPeopleRemaining) { this.totalPeopleRemaining = totalPeopleRemaining; }
}

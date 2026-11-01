package com.floodrescue.rescue.dto;

import com.floodrescue.rescue.domain.model.RescueAssessment;

import java.time.LocalDateTime;

/**
 * REST transfer object representing rescue demographic and water intelligence.
 * Explicitly distinguishes null/unreported values and presents them as "Unknown" (SRS requirement).
 */
public class RescueAssessmentDTO {

    private Long assessmentId;
    private Long requestId;
    private int version;

    // Raw integers (may be null if unknown)
    private Integer peopleToRescue;
    private Integer injuredCount;
    private Integer childrenCount;
    private Integer elderlyCount;
    private Integer mobilityLimitedCount;
    private Integer criticalMedicalCases;

    // Explicit human-readable display values (guaranteed "Unknown" if null)
    private String peopleToRescueDisplay;
    private String injuredDisplay;
    private String childrenDisplay;
    private String elderlyDisplay;
    private String mobilityLimitedDisplay;
    private String criticalMedicalDisplay;

    // Environmental & Water Intelligence
    private Double waterDepthMeters;
    private String waterDepthDisplay;
    private String currentSpeed;
    private String currentSpeedDisplay;
    private String waterTrend;
    private String waterTrendDisplay;
    private String accessDifficulty;
    private String accessDifficultyDisplay;

    private boolean shelterRequired;
    private String assessmentNotes;
    private LocalDateTime assessedAt;

    public RescueAssessmentDTO() {
    }

    public static RescueAssessmentDTO fromDomain(RescueAssessment domain) {
        if (domain == null) return null;

        RescueAssessmentDTO dto = new RescueAssessmentDTO();
        dto.assessmentId = domain.getAssessmentId();
        dto.requestId = domain.getRequestId();
        dto.version = domain.getVersion();

        dto.peopleToRescue = domain.getRawPeopleToRescue();
        dto.peopleToRescueDisplay = dto.peopleToRescue != null ? String.valueOf(dto.peopleToRescue) : "Unknown";

        dto.injuredCount = domain.getRawInjuredCount();
        dto.injuredDisplay = dto.injuredCount != null ? String.valueOf(dto.injuredCount) : "Unknown";

        dto.childrenCount = domain.getRawChildrenCount();
        dto.childrenDisplay = dto.childrenCount != null ? String.valueOf(dto.childrenCount) : "Unknown";

        dto.elderlyCount = domain.getRawElderlyCount();
        dto.elderlyDisplay = dto.elderlyCount != null ? String.valueOf(dto.elderlyCount) : "Unknown";

        dto.mobilityLimitedCount = domain.getRawMobilityLimitedCount();
        dto.mobilityLimitedDisplay = dto.mobilityLimitedCount != null ? String.valueOf(dto.mobilityLimitedCount) : "Unknown";

        dto.criticalMedicalCases = domain.getRawCriticalMedicalCases();
        dto.criticalMedicalDisplay = dto.criticalMedicalCases != null ? String.valueOf(dto.criticalMedicalCases) : "Unknown";

        if (domain.getWaterCondition() != null) {
            dto.waterDepthMeters = domain.getWaterCondition().getRawDepthMeters();
            dto.waterDepthDisplay = dto.waterDepthMeters != null
                    ? String.format("%.1f m", dto.waterDepthMeters)
                    : "Unknown";

            dto.currentSpeed = domain.getWaterCondition().getCurrentSpeed();
            dto.currentSpeedDisplay = (dto.currentSpeed != null && !dto.currentSpeed.equalsIgnoreCase("UNKNOWN"))
                    ? dto.currentSpeed
                    : "Unknown";

            dto.waterTrend = domain.getWaterCondition().getWaterTrend();
            dto.waterTrendDisplay = (dto.waterTrend != null && !dto.waterTrend.equalsIgnoreCase("UNKNOWN"))
                    ? dto.waterTrend
                    : "Unknown";
        } else {
            dto.waterDepthDisplay = "Unknown";
            dto.currentSpeedDisplay = "Unknown";
            dto.waterTrendDisplay = "Unknown";
        }

        if (domain.getAccessCondition() != null && domain.getAccessCondition().getDifficulty() != null) {
            com.floodrescue.model.enums.AccessDifficulty diff = domain.getAccessCondition().getDifficulty();
            dto.accessDifficulty = diff.name();
            dto.accessDifficultyDisplay = (diff == com.floodrescue.model.enums.AccessDifficulty.UNKNOWN)
                    ? "Unknown"
                    : diff.name();
        } else {
            dto.accessDifficulty = "UNKNOWN";
            dto.accessDifficultyDisplay = "Unknown";
        }

        dto.shelterRequired = domain.isShelterRequired();
        dto.assessmentNotes = domain.getAssessmentNotes();
        dto.assessedAt = domain.getAssessedAt();

        return dto;
    }

    public Long getAssessmentId() { return assessmentId; }
    public void setAssessmentId(Long assessmentId) { this.assessmentId = assessmentId; }

    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }

    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }

    public Integer getPeopleToRescue() { return peopleToRescue; }
    public void setPeopleToRescue(Integer peopleToRescue) { this.peopleToRescue = peopleToRescue; }

    public Integer getInjuredCount() { return injuredCount; }
    public void setInjuredCount(Integer injuredCount) { this.injuredCount = injuredCount; }

    public Integer getChildrenCount() { return childrenCount; }
    public void setChildrenCount(Integer childrenCount) { this.childrenCount = childrenCount; }

    public Integer getElderlyCount() { return elderlyCount; }
    public void setElderlyCount(Integer elderlyCount) { this.elderlyCount = elderlyCount; }

    public Integer getMobilityLimitedCount() { return mobilityLimitedCount; }
    public void setMobilityLimitedCount(Integer mobilityLimitedCount) { this.mobilityLimitedCount = mobilityLimitedCount; }

    public Integer getCriticalMedicalCases() { return criticalMedicalCases; }
    public void setCriticalMedicalCases(Integer criticalMedicalCases) { this.criticalMedicalCases = criticalMedicalCases; }

    public String getPeopleToRescueDisplay() { return peopleToRescueDisplay; }
    public void setPeopleToRescueDisplay(String peopleToRescueDisplay) { this.peopleToRescueDisplay = peopleToRescueDisplay; }

    public String getInjuredDisplay() { return injuredDisplay; }
    public void setInjuredDisplay(String injuredDisplay) { this.injuredDisplay = injuredDisplay; }

    public String getChildrenDisplay() { return childrenDisplay; }
    public void setChildrenDisplay(String childrenDisplay) { this.childrenDisplay = childrenDisplay; }

    public String getElderlyDisplay() { return elderlyDisplay; }
    public void setElderlyDisplay(String elderlyDisplay) { this.elderlyDisplay = elderlyDisplay; }

    public String getMobilityLimitedDisplay() { return mobilityLimitedDisplay; }
    public void setMobilityLimitedDisplay(String mobilityLimitedDisplay) { this.mobilityLimitedDisplay = mobilityLimitedDisplay; }

    public String getCriticalMedicalDisplay() { return criticalMedicalDisplay; }
    public void setCriticalMedicalDisplay(String criticalMedicalDisplay) { this.criticalMedicalDisplay = criticalMedicalDisplay; }

    public Double getWaterDepthMeters() { return waterDepthMeters; }
    public void setWaterDepthMeters(Double waterDepthMeters) { this.waterDepthMeters = waterDepthMeters; }

    public String getWaterDepthDisplay() { return waterDepthDisplay; }
    public void setWaterDepthDisplay(String waterDepthDisplay) { this.waterDepthDisplay = waterDepthDisplay; }

    public String getCurrentSpeed() { return currentSpeed; }
    public void setCurrentSpeed(String currentSpeed) { this.currentSpeed = currentSpeed; }

    public String getCurrentSpeedDisplay() { return currentSpeedDisplay; }
    public void setCurrentSpeedDisplay(String currentSpeedDisplay) { this.currentSpeedDisplay = currentSpeedDisplay; }

    public String getWaterTrend() { return waterTrend; }
    public void setWaterTrend(String waterTrend) { this.waterTrend = waterTrend; }

    public String getWaterTrendDisplay() { return waterTrendDisplay; }
    public void setWaterTrendDisplay(String waterTrendDisplay) { this.waterTrendDisplay = waterTrendDisplay; }

    public String getAccessDifficulty() { return accessDifficulty; }
    public void setAccessDifficulty(String accessDifficulty) { this.accessDifficulty = accessDifficulty; }

    public String getAccessDifficultyDisplay() { return accessDifficultyDisplay; }
    public void setAccessDifficultyDisplay(String accessDifficultyDisplay) { this.accessDifficultyDisplay = accessDifficultyDisplay; }

    public boolean isShelterRequired() { return shelterRequired; }
    public void setShelterRequired(boolean shelterRequired) { this.shelterRequired = shelterRequired; }

    public String getAssessmentNotes() { return assessmentNotes; }
    public void setAssessmentNotes(String assessmentNotes) { this.assessmentNotes = assessmentNotes; }

    public LocalDateTime getAssessedAt() { return assessedAt; }
    public void setAssessedAt(LocalDateTime assessedAt) { this.assessedAt = assessedAt; }
}

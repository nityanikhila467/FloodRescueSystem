package com.floodrescue.rescue.domain.model;

import com.floodrescue.rescue.domain.value.AccessCondition;
import com.floodrescue.rescue.domain.value.WaterCondition;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * Domain entity representing structured, rescue-specific intelligence for an emergency request.
 * Links to the shared EmergencyRequest strictly by requestId (zero entity duplication).
 *
 * Implements append-only immutability: updates create a new version with a newer timestamp.
 * Unknown demographic numbers are explicitly modeled using Integer (null = Unknown) and exposed as OptionalInt.
 */
public class RescueAssessment {

    private final Long assessmentId;
    private final Long requestId;
    private final int version;

    // Demographics: null indicates UNKNOWN (distinguishable from 0)
    private final Integer peopleToRescue;
    private final Integer injuredCount;
    private final Integer childrenCount;
    private final Integer elderlyCount;
    private final Integer mobilityLimitedCount;
    private final Integer criticalMedicalCases;

    private final WaterCondition waterCondition;
    private final AccessCondition accessCondition;
    private final boolean shelterRequired;
    private final LocalDateTime assessedAt;
    private final String assessmentNotes;

    public RescueAssessment(Long assessmentId, Long requestId, int version,
                            Integer peopleToRescue, Integer injuredCount,
                            Integer childrenCount, Integer elderlyCount,
                            Integer mobilityLimitedCount, Integer criticalMedicalCases,
                            WaterCondition waterCondition, AccessCondition accessCondition,
                            boolean shelterRequired, LocalDateTime assessedAt, String assessmentNotes) {
        if (requestId == null) {
            throw new IllegalArgumentException("Target emergency requestId cannot be null");
        }
        validateNonNegativeIfPresent(peopleToRescue, "People to rescue");
        validateNonNegativeIfPresent(injuredCount, "Injured count");
        validateNonNegativeIfPresent(childrenCount, "Children count");
        validateNonNegativeIfPresent(elderlyCount, "Elderly count");
        validateNonNegativeIfPresent(mobilityLimitedCount, "Mobility limited count");
        validateNonNegativeIfPresent(criticalMedicalCases, "Critical medical cases");

        this.assessmentId = assessmentId;
        this.requestId = requestId;
        this.version = Math.max(1, version);
        this.peopleToRescue = peopleToRescue;
        this.injuredCount = injuredCount;
        this.childrenCount = childrenCount;
        this.elderlyCount = elderlyCount;
        this.mobilityLimitedCount = mobilityLimitedCount;
        this.criticalMedicalCases = criticalMedicalCases;
        this.waterCondition = waterCondition != null ? waterCondition : WaterCondition.unknown();
        this.accessCondition = accessCondition != null ? accessCondition : AccessCondition.unknown();
        this.shelterRequired = shelterRequired;
        this.assessedAt = assessedAt != null ? assessedAt : LocalDateTime.now();
        this.assessmentNotes = assessmentNotes != null ? assessmentNotes : "";
    }

    private static void validateNonNegativeIfPresent(Integer value, String fieldName) {
        if (value != null && value < 0) {
            throw new IllegalArgumentException(fieldName + " cannot be negative");
        }
    }

    public Long getAssessmentId() {
        return assessmentId;
    }

    public Long getRequestId() {
        return requestId;
    }

    public int getVersion() {
        return version;
    }

    public OptionalInt getPeopleToRescue() {
        return peopleToRescue != null ? OptionalInt.of(peopleToRescue) : OptionalInt.empty();
    }

    public OptionalInt getInjuredCount() {
        return injuredCount != null ? OptionalInt.of(injuredCount) : OptionalInt.empty();
    }

    public OptionalInt getChildrenCount() {
        return childrenCount != null ? OptionalInt.of(childrenCount) : OptionalInt.empty();
    }

    public OptionalInt getElderlyCount() {
        return elderlyCount != null ? OptionalInt.of(elderlyCount) : OptionalInt.empty();
    }

    public OptionalInt getMobilityLimitedCount() {
        return mobilityLimitedCount != null ? OptionalInt.of(mobilityLimitedCount) : OptionalInt.empty();
    }

    public OptionalInt getCriticalMedicalCases() {
        return criticalMedicalCases != null ? OptionalInt.of(criticalMedicalCases) : OptionalInt.empty();
    }

    public Integer getRawPeopleToRescue() {
        return peopleToRescue;
    }

    public Integer getRawInjuredCount() {
        return injuredCount;
    }

    public Integer getRawChildrenCount() {
        return childrenCount;
    }

    public Integer getRawElderlyCount() {
        return elderlyCount;
    }

    public Integer getRawMobilityLimitedCount() {
        return mobilityLimitedCount;
    }

    public Integer getRawCriticalMedicalCases() {
        return criticalMedicalCases;
    }

    public WaterCondition getWaterCondition() {
        return waterCondition;
    }

    public AccessCondition getAccessCondition() {
        return accessCondition;
    }

    public boolean isShelterRequired() {
        return shelterRequired;
    }

    public LocalDateTime getAssessedAt() {
        return assessedAt;
    }

    public String getAssessmentNotes() {
        return assessmentNotes;
    }

    public boolean hasCriticalMedicalNeed() {
        return (criticalMedicalCases != null && criticalMedicalCases > 0) ||
                (injuredCount != null && injuredCount > 0);
    }

    public int getEffectivePeopleCount() {
        if (peopleToRescue != null && peopleToRescue > 0) {
            return peopleToRescue;
        }
        int sum = 0;
        if (childrenCount != null) sum += childrenCount;
        if (elderlyCount != null) sum += elderlyCount;
        if (mobilityLimitedCount != null) sum += mobilityLimitedCount;
        if (criticalMedicalCases != null) sum += criticalMedicalCases;
        return Math.max(1, sum);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RescueAssessment that)) return false;
        return version == that.version &&
                Objects.equals(assessmentId, that.assessmentId) &&
                Objects.equals(requestId, that.requestId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(assessmentId, requestId, version);
    }

    @Override
    public String toString() {
        return String.format("RescueAssessment[#%d v%d for Req#%d: people=%s, water=%s, shelter=%b]",
                assessmentId, version, requestId, peopleToRescue != null ? peopleToRescue : "Unknown", waterCondition, shelterRequired);
    }
}


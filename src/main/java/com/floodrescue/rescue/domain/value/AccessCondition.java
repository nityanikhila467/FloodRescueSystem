package com.floodrescue.rescue.domain.value;

import com.floodrescue.model.enums.AccessDifficulty;

import java.util.Objects;

/**
 * Value object modeling terrain access constraints, hazards, and vehicle requirements.
 * Reuses Person 1's AccessDifficulty without redefining it.
 */
public final class AccessCondition {

    private final AccessDifficulty difficulty;
    private final String physicalHazards;
    private final boolean boatRequired;

    public AccessCondition(AccessDifficulty difficulty, String physicalHazards, boolean boatRequired) {
        this.difficulty = difficulty != null ? difficulty : AccessDifficulty.UNKNOWN;
        this.physicalHazards = physicalHazards != null ? physicalHazards.trim() : "";
        this.boatRequired = boatRequired || this.difficulty == AccessDifficulty.DIFFICULT || this.difficulty == AccessDifficulty.BLOCKED;
    }

    public static AccessCondition unknown() {
        return new AccessCondition(AccessDifficulty.UNKNOWN, "Unknown hazards", true);
    }

    public AccessDifficulty getDifficulty() {
        return difficulty;
    }

    public String getPhysicalHazards() {
        return physicalHazards;
    }

    public boolean isBoatRequired() {
        return boatRequired;
    }

    public boolean isBlocked() {
        return difficulty == AccessDifficulty.BLOCKED;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AccessCondition that)) return false;
        return boatRequired == that.boatRequired &&
                difficulty == that.difficulty &&
                Objects.equals(physicalHazards, that.physicalHazards);
    }

    @Override
    public int hashCode() {
        return Objects.hash(difficulty, physicalHazards, boatRequired);
    }

    @Override
    public String toString() {
        return "AccessCondition[difficulty=" + difficulty + ", hazards='" + physicalHazards + "', boatRequired=" + boatRequired + "]";
    }
}


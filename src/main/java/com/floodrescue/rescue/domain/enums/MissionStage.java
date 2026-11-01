package com.floodrescue.rescue.domain.enums;

/**
 * Sequential operational milestones of a deployed field mission.
 */
public enum MissionStage {
    PLAN_APPROVED(1, "Plan Approved"),
    DISPATCHED(2, "Units Dispatched"),
    ARRIVED_AT_SCENE(3, "Arrived at Rescue Scene"),
    EVACUATION_STARTED(4, "Evacuation / Extraction in Progress"),
    ARRIVED_AT_SHELTER(5, "Arrived at Destination Shelter"),
    COMPLETION_CONFIRMED(6, "Mission Completion Confirmed");

    private final int sequence;
    private final String displayLabel;

    MissionStage(int sequence, String displayLabel) {
        this.sequence = sequence;
        this.displayLabel = displayLabel;
    }

    public int getSequence() {
        return sequence;
    }

    public String getDisplayLabel() {
        return displayLabel;
    }

    public boolean canTransitionTo(MissionStage nextStage) {
        if (nextStage == null) return false;
        // Allows advancing forward in sequence or repeating current stage for multi-trips
        return nextStage.sequence >= this.sequence;
    }
}


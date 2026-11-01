package com.floodrescue.rescue.domain.enums;

/**
 * Specific constraint violation categories explaining plan infeasibility.
 */
public enum ConstraintFailureType {
    INSUFFICIENT_BOAT_CAPACITY("Boat passenger capacity cannot accommodate evacuees within permissible trip limits"),
    BOAT_UNSUITABLE_FOR_WATER("Boat hull/draft unsuitable for reported water level or turbulent currents"),
    TEAM_LACKS_QUALIFICATION("Rescue team lacks required certifications (e.g., Swift-Water Rescue, Trauma First Aid)"),
    REQUIRED_EQUIPMENT_MISSING("Essential specialized equipment (e.g., stretchers, pediatric PFDs) not available"),
    SHELTER_FULL_OR_CLOSED("Destination shelter is closed or has insufficient remaining beds"),
    SHELTER_LACKS_MEDICAL("Shelter does not provide required medical/trauma triage capabilities"),
    ROUTE_BLOCKED_OR_RESTRICTED("Navigable water corridor is obstructed by physical hazards or downed power lines"),
    RESOURCE_UNAVAILABLE("Boat, team, or equipment is currently allocated or undergoing maintenance");

    private final String defaultExplanation;

    ConstraintFailureType(String defaultExplanation) {
        this.defaultExplanation = defaultExplanation;
    }

    public String getDefaultExplanation() {
        return defaultExplanation;
    }
}


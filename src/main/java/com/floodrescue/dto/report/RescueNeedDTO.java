package com.floodrescue.dto.report;

import com.floodrescue.model.enums.AccessDifficulty;

/**
 * Type-specific details for a Rescue emergency request.
 */
public class RescueNeedDTO {
    private int peopleInImmediateDanger = 0;
    private AccessDifficulty accessDifficulty = AccessDifficulty.UNKNOWN;
    private String hazardDetails;

    public RescueNeedDTO() {
    }

    public RescueNeedDTO(int peopleInImmediateDanger, AccessDifficulty accessDifficulty, String hazardDetails) {
        this.peopleInImmediateDanger = peopleInImmediateDanger;
        this.accessDifficulty = accessDifficulty;
        this.hazardDetails = hazardDetails;
    }

    public int getPeopleInImmediateDanger() {
        return peopleInImmediateDanger;
    }

    public void setPeopleInImmediateDanger(int peopleInImmediateDanger) {
        this.peopleInImmediateDanger = peopleInImmediateDanger;
    }

    public AccessDifficulty getAccessDifficulty() {
        return accessDifficulty;
    }

    public void setAccessDifficulty(AccessDifficulty accessDifficulty) {
        this.accessDifficulty = accessDifficulty;
    }

    public String getHazardDetails() {
        return hazardDetails;
    }

    public void setHazardDetails(String hazardDetails) {
        this.hazardDetails = hazardDetails;
    }
}

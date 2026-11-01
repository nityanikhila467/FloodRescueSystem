package com.floodrescue.model;

import com.floodrescue.model.enums.AccessDifficulty;
import com.floodrescue.model.enums.RequestType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * Rescue emergency request subtype.
 * Subclass columns must allow NULL in SINGLE_TABLE inheritance.
 */
@Entity
@DiscriminatorValue("RESCUE")
public class RescueRequest extends EmergencyRequest {

    @Column(name = "people_in_immediate_danger")
    private int peopleInImmediateDanger = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "access_difficulty", length = 20)
    private AccessDifficulty accessDifficulty = AccessDifficulty.UNKNOWN;

    @Column(name = "hazard_details")
    private String hazardDetails;

    public RescueRequest() {
        super(RequestType.RESCUE);
    }

    public RescueRequest(int peopleInImmediateDanger, AccessDifficulty accessDifficulty, String hazardDetails) {
        super(RequestType.RESCUE);
        setPeopleInImmediateDanger(peopleInImmediateDanger);
        setAccessDifficulty(accessDifficulty);
        this.hazardDetails = hazardDetails;
    }

    @Override
    public String getRequestTypeLabel() {
        return "RESCUE";
    }

    public int getPeopleInImmediateDanger() {
        return peopleInImmediateDanger;
    }

    public void setPeopleInImmediateDanger(int peopleInImmediateDanger) {
        if (peopleInImmediateDanger < 0) {
            throw new IllegalArgumentException("People in immediate danger cannot be negative: " + peopleInImmediateDanger);
        }
        this.peopleInImmediateDanger = peopleInImmediateDanger;
        if (peopleInImmediateDanger > 0) {
            setImmediateDanger(true);
        }
        setPeopleAffected(peopleInImmediateDanger);
    }

    public AccessDifficulty getAccessDifficulty() {
        return accessDifficulty;
    }

    public void setAccessDifficulty(AccessDifficulty accessDifficulty) {
        this.accessDifficulty = accessDifficulty != null ? accessDifficulty : AccessDifficulty.UNKNOWN;
    }

    public String getHazardDetails() {
        return hazardDetails;
    }

    public void setHazardDetails(String hazardDetails) {
        this.hazardDetails = hazardDetails;
    }

    @Override
    public String getSpecificDetails() {
        return "Immediate Danger: " + peopleInImmediateDanger +
                ", Access: " + accessDifficulty +
                (hazardDetails != null ? ", Hazard: " + hazardDetails : "");
    }

    @Override
    public void setSpecificDetails(String details) {
        this.hazardDetails = details;
    }
}

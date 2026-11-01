package com.floodrescue.model;

import com.floodrescue.model.enums.RequestType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * Evacuation emergency request subtype.
 * Subclass columns must allow NULL in SINGLE_TABLE inheritance.
 */
@Entity
@DiscriminatorValue("EVACUATION")
public class EvacuationRequest extends EmergencyRequest {

    @Column(name = "children")
    private int children = 0;

    @Column(name = "elderly")
    private int elderly = 0;

    @Column(name = "preferred_destination")
    private String preferredDestination;

    public EvacuationRequest() {
        super(RequestType.EVACUATION);
    }

    public EvacuationRequest(int children, int elderly, String preferredDestination) {
        super(RequestType.EVACUATION);
        setChildren(children);
        setElderly(elderly);
        this.preferredDestination = preferredDestination;
    }

    @Override
    public String getRequestTypeLabel() {
        return "EVACUATION";
    }

    public int getChildren() {
        return children;
    }

    public void setChildren(int children) {
        if (children < 0) {
            throw new IllegalArgumentException("Children count cannot be negative: " + children);
        }
        this.children = children;
        setPeopleAffected(this.children + this.elderly);
    }

    public int getElderly() {
        return elderly;
    }

    public void setElderly(int elderly) {
        if (elderly < 0) {
            throw new IllegalArgumentException("Elderly count cannot be negative: " + elderly);
        }
        this.elderly = elderly;
        setPeopleAffected(this.children + this.elderly);
    }

    public String getPreferredDestination() {
        return preferredDestination;
    }

    public void setPreferredDestination(String preferredDestination) {
        this.preferredDestination = preferredDestination;
    }

    @Override
    public String getSpecificDetails() {
        return "Children: " + children +
                ", Elderly: " + elderly +
                (preferredDestination != null ? ", Destination: " + preferredDestination : "");
    }

    @Override
    public void setSpecificDetails(String details) {
        this.preferredDestination = details;
    }
}

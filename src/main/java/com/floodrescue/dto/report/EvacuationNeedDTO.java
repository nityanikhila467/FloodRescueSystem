package com.floodrescue.dto.report;

/**
 * Type-specific details for an Evacuation emergency request.
 */
public class EvacuationNeedDTO {
    private int children = 0;
    private int elderly = 0;
    private String preferredDestination;

    public EvacuationNeedDTO() {
    }

    public EvacuationNeedDTO(int children, int elderly, String preferredDestination) {
        this.children = children;
        this.elderly = elderly;
        this.preferredDestination = preferredDestination;
    }

    public int getChildren() {
        return children;
    }

    public void setChildren(int children) {
        this.children = children;
    }

    public int getElderly() {
        return elderly;
    }

    public void setElderly(int elderly) {
        this.elderly = elderly;
    }

    public String getPreferredDestination() {
        return preferredDestination;
    }

    public void setPreferredDestination(String preferredDestination) {
        this.preferredDestination = preferredDestination;
    }
}

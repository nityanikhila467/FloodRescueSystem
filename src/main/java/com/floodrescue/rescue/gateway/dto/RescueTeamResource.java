package com.floodrescue.rescue.gateway.dto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Read-only representation of a rescue team supplied by the Resource Management module.
 */
public class RescueTeamResource {

    private final String teamId;
    private final String name;
    private final int memberCount;
    private final List<String> certifications; // e.g., SWIFT_WATER_RESCUE, PARAMEDIC_TRIAGE, PEDIATRIC_CARE
    private final String stagingZone;
    private boolean available;

    public RescueTeamResource(String teamId, String name, int memberCount,
                              List<String> certifications, String stagingZone, boolean available) {
        this.teamId = teamId;
        this.name = name;
        this.memberCount = memberCount;
        this.certifications = certifications != null ? Collections.unmodifiableList(new ArrayList<>(certifications)) : Collections.emptyList();
        this.stagingZone = stagingZone != null ? stagingZone : "Zone A";
        this.available = available;
    }

    public boolean hasCertification(String cert) {
        if (cert == null) return false;
        return certifications.stream().anyMatch(c -> c.equalsIgnoreCase(cert.trim()));
    }

    public String getTeamId() {
        return teamId;
    }

    public String getName() {
        return name;
    }

    public int getMemberCount() {
        return memberCount;
    }

    public List<String> getCertifications() {
        return certifications;
    }

    public String getStagingZone() {
        return stagingZone;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    @Override
    public String toString() {
        return String.format("RescueTeam[%s - %s (Members: %d, Certs: %s, Avail: %b)]",
                teamId, name, memberCount, certifications, available);
    }
}


package com.floodrescue.rescue.dto;

import com.floodrescue.dto.response.EmergencyRequestResponseDTO;
import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.RescueRequest;

/**
 * Tactical response DTO for the Rescue & Evacuation Operations Center.
 * Preserves the original reported headcount while explicitly exposing
 * delivered evacuees and remaining individuals across all field missions.
 */
public class TacticalRequestDTO extends EmergencyRequestResponseDTO {

    private int originalPeople;
    private int deliveredPeople;
    private int remainingPeople;

    public TacticalRequestDTO() {
    }

    public static TacticalRequestDTO fromEntity(EmergencyRequest entity, int delivered, int remaining) {
        if (entity == null) return null;
        EmergencyRequestResponseDTO base = EmergencyRequestResponseDTO.fromEntity(entity);

        TacticalRequestDTO dto = new TacticalRequestDTO();
        dto.setRequestId(base.getRequestId());
        dto.setCorrelationId(base.getCorrelationId());
        dto.setZoneId(base.getZoneId());
        dto.setZoneName(base.getZoneName());
        dto.setRequestType(base.getRequestType());
        dto.setRequestTypeLabel(base.getRequestTypeLabel());
        dto.setStatus(base.getStatus());
        dto.setSeverity(base.getSeverity());
        dto.setPeopleAffected(base.getPeopleAffected()); // Preserves original count
        dto.setImmediateDanger(base.isImmediateDanger());
        dto.setReviewRequired(base.isReviewRequired());
        dto.setDescription(base.getDescription());
        dto.setReportedAt(base.getReportedAt());
        dto.setSpecificDetails(base.getSpecificDetails());

        int orig = base.getPeopleAffected();
        if (entity instanceof RescueRequest rescue) {
            orig = Math.max(orig, rescue.getPeopleInImmediateDanger());
        }
        dto.setPeopleAffected(orig);
        dto.originalPeople = orig;
        dto.deliveredPeople = delivered;
        dto.remainingPeople = remaining;

        return dto;
    }

    public int getOriginalPeople() {
        return originalPeople;
    }

    public void setOriginalPeople(int originalPeople) {
        this.originalPeople = originalPeople;
    }

    public int getDeliveredPeople() {
        return deliveredPeople;
    }

    public void setDeliveredPeople(int deliveredPeople) {
        this.deliveredPeople = deliveredPeople;
    }

    public int getRemainingPeople() {
        return remainingPeople;
    }

    public void setRemainingPeople(int remainingPeople) {
        this.remainingPeople = remainingPeople;
    }
}

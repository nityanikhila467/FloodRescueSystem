package com.floodrescue.rescue.dto;

import com.floodrescue.rescue.domain.model.EvacuationRecord;

import java.time.LocalDateTime;

/**
 * REST transfer object representing an individual evacuation delivery record or partial trip.
 */
public class EvacuationRecordDTO {

    private String recordId;
    private String missionId;
    private Long requestId;
    private int tripNumber;

    private int peoplePickedUp;
    private int peopleDelivered;
    private int peopleRemaining;
    private int peopleUnaccountedFor;

    private String destinationShelterId;
    private String destinationShelterName;
    private String outcomeType;
    private String incidentNotes;
    private boolean followUpRequired;
    private LocalDateTime recordedAt;

    public EvacuationRecordDTO() {
    }

    public static EvacuationRecordDTO fromDomain(EvacuationRecord r) {
        return fromDomain(r, null);
    }

    public static EvacuationRecordDTO fromDomain(EvacuationRecord r, String shelterName) {
        if (r == null) return null;
        EvacuationRecordDTO dto = new EvacuationRecordDTO();
        dto.recordId = r.getRecordId();
        dto.missionId = r.getMissionId();
        dto.requestId = r.getRequestId();
        dto.tripNumber = r.getTripNumber();
        dto.peoplePickedUp = r.getPeoplePickedUp();
        dto.peopleDelivered = r.getPeopleDelivered();
        dto.peopleRemaining = r.getPeopleRemaining();
        dto.peopleUnaccountedFor = r.getPeopleUnaccountedFor();
        dto.destinationShelterId = r.getDestinationShelterId();
        dto.destinationShelterName = (shelterName != null && !shelterName.trim().isEmpty())
                ? shelterName
                : r.getDestinationShelterId();
        dto.outcomeType = r.getOutcomeType() != null ? r.getOutcomeType().name() : "PARTIAL_EVACUATION";
        dto.incidentNotes = r.getIncidentNotes();
        dto.followUpRequired = r.isFollowUpRequired();
        dto.recordedAt = r.getRecordedAt();
        return dto;
    }

    public String getRecordId() { return recordId; }
    public void setRecordId(String recordId) { this.recordId = recordId; }

    public String getMissionId() { return missionId; }
    public void setMissionId(String missionId) { this.missionId = missionId; }

    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }

    public int getTripNumber() { return tripNumber; }
    public void setTripNumber(int tripNumber) { this.tripNumber = tripNumber; }

    public int getPeoplePickedUp() { return peoplePickedUp; }
    public void setPeoplePickedUp(int peoplePickedUp) { this.peoplePickedUp = peoplePickedUp; }

    public int getPeopleDelivered() { return peopleDelivered; }
    public void setPeopleDelivered(int peopleDelivered) { this.peopleDelivered = peopleDelivered; }

    public int getPeopleRemaining() { return peopleRemaining; }
    public void setPeopleRemaining(int peopleRemaining) { this.peopleRemaining = peopleRemaining; }

    public int getPeopleUnaccountedFor() { return peopleUnaccountedFor; }
    public void setPeopleUnaccountedFor(int peopleUnaccountedFor) { this.peopleUnaccountedFor = peopleUnaccountedFor; }

    public String getDestinationShelterId() { return destinationShelterId; }
    public void setDestinationShelterId(String destinationShelterId) { this.destinationShelterId = destinationShelterId; }

    public String getDestinationShelterName() { return destinationShelterName; }
    public void setDestinationShelterName(String destinationShelterName) { this.destinationShelterName = destinationShelterName; }

    public String getOutcomeType() { return outcomeType; }
    public void setOutcomeType(String outcomeType) { this.outcomeType = outcomeType; }

    public String getIncidentNotes() { return incidentNotes; }
    public void setIncidentNotes(String incidentNotes) { this.incidentNotes = incidentNotes; }

    public boolean isFollowUpRequired() { return followUpRequired; }
    public void setFollowUpRequired(boolean followUpRequired) { this.followUpRequired = followUpRequired; }

    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
}

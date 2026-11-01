package com.floodrescue.rescue.domain.model;

import com.floodrescue.rescue.domain.enums.EvacuationOutcomeType;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Domain entity recording the verified operational outcome of an evacuation stop or trip.
 * Enforces partial evacuation accounting: tracks remaining individuals to guarantee requests stay open.
 */
public class EvacuationRecord {

    private final String recordId;
    private final String missionId;
    private final Long requestId;
    private final int tripNumber;

    private final int peoplePickedUp;
    private final int peopleDelivered;
    private final int peopleRemaining;
    private final int peopleUnaccountedFor;

    private final String destinationShelterId;
    private final EvacuationOutcomeType outcomeType;
    private final String incidentNotes;
    private final boolean followUpRequired;
    private final LocalDateTime recordedAt;

    public EvacuationRecord(String recordId, String missionId, Long requestId, int tripNumber,
                            int peoplePickedUp, int peopleDelivered, int peopleRemaining,
                            int peopleUnaccountedFor, String destinationShelterId,
                            EvacuationOutcomeType outcomeType, String incidentNotes,
                            boolean followUpRequired, LocalDateTime recordedAt) {
        if (recordId == null || recordId.trim().isEmpty()) {
            throw new IllegalArgumentException("Record ID cannot be null or empty");
        }
        if (missionId == null || missionId.trim().isEmpty()) {
            throw new IllegalArgumentException("Mission ID cannot be null or empty");
        }
        if (tripNumber < 1) {
            throw new IllegalArgumentException("Trip number must be at least 1");
        }
        this.recordId = recordId.trim();
        this.missionId = missionId.trim();
        this.requestId = requestId;
        this.tripNumber = tripNumber;
        this.peoplePickedUp = Math.max(0, peoplePickedUp);
        this.peopleDelivered = Math.max(0, peopleDelivered);
        this.peopleRemaining = Math.max(0, peopleRemaining);
        this.peopleUnaccountedFor = Math.max(0, peopleUnaccountedFor);
        this.destinationShelterId = destinationShelterId != null ? destinationShelterId : "N/A";
        this.outcomeType = outcomeType != null ? outcomeType : (peopleRemaining > 0 ? EvacuationOutcomeType.PARTIAL_EVACUATION : EvacuationOutcomeType.FULL_EVACUATION);
        this.incidentNotes = incidentNotes != null ? incidentNotes : "";
        this.followUpRequired = followUpRequired || peopleRemaining > 0 || peopleUnaccountedFor > 0;
        this.recordedAt = recordedAt != null ? recordedAt : LocalDateTime.now();
    }

    public boolean isCompletelyResolved() {
        return peopleRemaining == 0 && peopleUnaccountedFor == 0;
    }

    public String getRecordId() {
        return recordId;
    }

    public String getMissionId() {
        return missionId;
    }

    public Long getRequestId() {
        return requestId;
    }

    public int getTripNumber() {
        return tripNumber;
    }

    public int getPeoplePickedUp() {
        return peoplePickedUp;
    }

    public int getPeopleDelivered() {
        return peopleDelivered;
    }

    public int getPeopleRemaining() {
        return peopleRemaining;
    }

    public int getPeopleUnaccountedFor() {
        return peopleUnaccountedFor;
    }

    public String getDestinationShelterId() {
        return destinationShelterId;
    }

    public EvacuationOutcomeType getOutcomeType() {
        return outcomeType;
    }

    public String getIncidentNotes() {
        return incidentNotes;
    }

    public boolean isFollowUpRequired() {
        return followUpRequired;
    }

    public LocalDateTime getRecordedAt() {
        return recordedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EvacuationRecord that)) return false;
        return Objects.equals(recordId, that.recordId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(recordId);
    }

    @Override
    public String toString() {
        return String.format("EvacuationRecord[%s for Mission %s (Trip %d): Delivered=%d, Remaining=%d, Unaccounted=%d, Shelter=%s]",
                recordId, missionId, tripNumber, peopleDelivered, peopleRemaining, peopleUnaccountedFor, destinationShelterId);
    }
}


package com.floodrescue.rescue.dto;

/**
 * Request payload for logging an operational evacuation trip / milestone.
 * Used to verify partial evacuations (e.g. 24 of 28 delivered, leaving 4 remaining).
 */
public class RecordTripRequestDTO {

    private int tripNumber = 1;
    private int peoplePickedUp;
    private int peopleDelivered;
    private String destinationShelterId;
    private int peopleRemaining;
    private int peopleUnaccountedFor = 0;
    private String notes;

    public RecordTripRequestDTO() {
    }

    public RecordTripRequestDTO(int tripNumber, int peoplePickedUp, int peopleDelivered,
                                String destinationShelterId, int peopleRemaining,
                                int peopleUnaccountedFor, String notes) {
        this.tripNumber = Math.max(1, tripNumber);
        this.peoplePickedUp = Math.max(0, peoplePickedUp);
        this.peopleDelivered = Math.max(0, peopleDelivered);
        this.destinationShelterId = destinationShelterId;
        this.peopleRemaining = Math.max(0, peopleRemaining);
        this.peopleUnaccountedFor = Math.max(0, peopleUnaccountedFor);
        this.notes = notes;
    }

    public void validate() {
        if (tripNumber < 1) {
            throw new IllegalArgumentException("Trip number must be at least 1");
        }
        if (peoplePickedUp < 0 || peopleDelivered < 0 || peopleRemaining < 0 || peopleUnaccountedFor < 0) {
            throw new IllegalArgumentException("Headcounts cannot be negative");
        }
        if (destinationShelterId == null || destinationShelterId.trim().isEmpty()) {
            throw new IllegalArgumentException("Destination shelter ID cannot be empty");
        }
    }

    public int getTripNumber() { return tripNumber; }
    public void setTripNumber(int tripNumber) { this.tripNumber = tripNumber; }

    public int getPeoplePickedUp() { return peoplePickedUp; }
    public void setPeoplePickedUp(int peoplePickedUp) { this.peoplePickedUp = peoplePickedUp; }

    public int getPeopleDelivered() { return peopleDelivered; }
    public void setPeopleDelivered(int peopleDelivered) { this.peopleDelivered = peopleDelivered; }

    public String getDestinationShelterId() { return destinationShelterId; }
    public void setDestinationShelterId(String destinationShelterId) { this.destinationShelterId = destinationShelterId; }

    public int getPeopleRemaining() { return peopleRemaining; }
    public void setPeopleRemaining(int peopleRemaining) { this.peopleRemaining = peopleRemaining; }

    public int getPeopleUnaccountedFor() { return peopleUnaccountedFor; }
    public void setPeopleUnaccountedFor(int peopleUnaccountedFor) { this.peopleUnaccountedFor = peopleUnaccountedFor; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}

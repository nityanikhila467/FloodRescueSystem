package com.floodrescue.rescue.domain.value;

import java.util.Objects;

/**
 * Value object modeling multi-trip calculations when evacuee counts exceed boat usable capacity.
 */
public final class TripSchedule {

    private final int totalTrips;
    private final int peoplePerStandardTrip;
    private final int finalTripPeople;
    private final double estimatedTotalTimeMinutes;

    public TripSchedule(int totalTrips, int peoplePerStandardTrip, int finalTripPeople, double estimatedTotalTimeMinutes) {
        if (totalTrips < 1) {
            throw new IllegalArgumentException("Trip count must be at least 1");
        }
        this.totalTrips = totalTrips;
        this.peoplePerStandardTrip = Math.max(0, peoplePerStandardTrip);
        this.finalTripPeople = Math.max(0, finalTripPeople);
        this.estimatedTotalTimeMinutes = Math.max(0.0, estimatedTotalTimeMinutes);
    }

    public static TripSchedule compute(int totalPeople, int boatCapacity, double oneWayMinutes) {
        if (boatCapacity <= 0) {
            throw new IllegalArgumentException("Boat capacity must be positive");
        }
        if (totalPeople <= 0) {
            return new TripSchedule(1, 0, 0, oneWayMinutes * 2);
        }

        int trips = (int) Math.ceil((double) totalPeople / boatCapacity);
        int finalTrip = totalPeople % boatCapacity == 0 ? boatCapacity : totalPeople % boatCapacity;
        // Total round-trip time: (2 * trips - 1) one-way legs plus 10 min turnaround per trip
        double totalTime = ((2 * trips - 1) * oneWayMinutes) + ((trips - 1) * 10.0);

        return new TripSchedule(trips, boatCapacity, finalTrip, totalTime);
    }

    public int getTotalTrips() {
        return totalTrips;
    }

    public int getPeoplePerStandardTrip() {
        return peoplePerStandardTrip;
    }

    public int getFinalTripPeople() {
        return finalTripPeople;
    }

    public double getEstimatedTotalTimeMinutes() {
        return estimatedTotalTimeMinutes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TripSchedule that)) return false;
        return totalTrips == that.totalTrips &&
                peoplePerStandardTrip == that.peoplePerStandardTrip &&
                finalTripPeople == that.finalTripPeople;
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalTrips, peoplePerStandardTrip, finalTripPeople);
    }

    @Override
    public String toString() {
        return String.format("%d trip(s) (Standard: %d, Final: %d, Est. Duration: %.0f min)",
                totalTrips, peoplePerStandardTrip, finalTripPeople, estimatedTotalTimeMinutes);
    }
}


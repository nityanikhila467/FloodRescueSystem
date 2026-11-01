package com.floodrescue.supply.domain.value;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable value object representing a planned multi-stop overland transit itinerary.
 * Details the sequence of target zones, aggregate transit distance, and estimated travel duration.
 */
public final class MultiStopRoute {

    private final List<Integer> orderedZoneIds;
    private final List<String> orderedZoneNames;
    private final double totalDistanceKm;
    private final double estimatedTravelDurationMinutes;

    public MultiStopRoute(List<Integer> orderedZoneIds,
                          List<String> orderedZoneNames,
                          double totalDistanceKm,
                          double estimatedTravelDurationMinutes) {
        if (Double.isNaN(totalDistanceKm) || Double.isInfinite(totalDistanceKm) || totalDistanceKm < 0.0) {
            throw new IllegalArgumentException("Total distance must be a finite, non-negative value: " + totalDistanceKm);
        }
        if (Double.isNaN(estimatedTravelDurationMinutes) || Double.isInfinite(estimatedTravelDurationMinutes) || estimatedTravelDurationMinutes < 0.0) {
            throw new IllegalArgumentException("Estimated travel duration must be a finite, non-negative value: " + estimatedTravelDurationMinutes);
        }

        this.orderedZoneIds = orderedZoneIds != null
                ? Collections.unmodifiableList(new ArrayList<>(orderedZoneIds))
                : Collections.emptyList();
        this.orderedZoneNames = orderedZoneNames != null
                ? Collections.unmodifiableList(new ArrayList<>(orderedZoneNames))
                : Collections.emptyList();
        this.totalDistanceKm = totalDistanceKm;
        this.estimatedTravelDurationMinutes = estimatedTravelDurationMinutes;
    }

    public static MultiStopRoute empty() {
        return new MultiStopRoute(Collections.emptyList(), Collections.emptyList(), 0.0, 0.0);
    }

    public List<Integer> getOrderedZoneIds() {
        return orderedZoneIds;
    }

    public List<String> getOrderedZoneNames() {
        return orderedZoneNames;
    }

    public int getStopCount() {
        return orderedZoneIds.size();
    }

    public double getTotalDistanceKm() {
        return totalDistanceKm;
    }

    public double getEstimatedTravelDurationMinutes() {
        return estimatedTravelDurationMinutes;
    }

    public String getRouteSummaryDescription() {
        if (orderedZoneNames.isEmpty()) {
            return "No stops planned";
        }
        return String.join(" -> ", orderedZoneNames) + " (" + String.format("%.1f", totalDistanceKm) + " km, ~" +
                Math.round(estimatedTravelDurationMinutes) + " mins)";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MultiStopRoute that)) return false;
        return Double.compare(that.totalDistanceKm, totalDistanceKm) == 0 &&
                Double.compare(that.estimatedTravelDurationMinutes, estimatedTravelDurationMinutes) == 0 &&
                Objects.equals(orderedZoneIds, that.orderedZoneIds) &&
                Objects.equals(orderedZoneNames, that.orderedZoneNames);
    }

    @Override
    public int hashCode() {
        return Objects.hash(orderedZoneIds, orderedZoneNames, totalDistanceKm, estimatedTravelDurationMinutes);
    }

    @Override
    public String toString() {
        return "MultiStopRoute{" +
                "stops=" + orderedZoneNames +
                ", totalDistance=" + String.format("%.1f", totalDistanceKm) + " km" +
                ", duration=" + String.format("%.1f", estimatedTravelDurationMinutes) + " mins" +
                '}';
    }
}


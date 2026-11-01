package com.floodrescue.rescue.domain.value;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Value object representing a navigable water corridor computed between origin and destination.
 */
public final class RouteSummary {

    private final String origin;
    private final String destination;
    private final double distanceKm;
    private final double estimatedTravelTimeMinutes;
    private final List<String> waypoints;
    private final boolean blocked;
    private final String blockageReason;

    public RouteSummary(String origin, String destination, double distanceKm,
                        double estimatedTravelTimeMinutes, List<String> waypoints,
                        boolean blocked, String blockageReason) {
        this.origin = origin != null ? origin : "Unknown Origin";
        this.destination = destination != null ? destination : "Unknown Destination";
        this.distanceKm = Math.max(0.0, distanceKm);
        this.estimatedTravelTimeMinutes = Math.max(0.0, estimatedTravelTimeMinutes);
        this.waypoints = waypoints != null ? Collections.unmodifiableList(new ArrayList<>(waypoints)) : Collections.emptyList();
        this.blocked = blocked;
        this.blockageReason = blockageReason != null ? blockageReason : "";
    }

    public static RouteSummary blocked(String origin, String destination, String reason) {
        return new RouteSummary(origin, destination, 0.0, 0.0, Collections.emptyList(), true, reason);
    }

    public String getOrigin() {
        return origin;
    }

    public String getDestination() {
        return destination;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public double getEstimatedTravelTimeMinutes() {
        return estimatedTravelTimeMinutes;
    }

    public List<String> getWaypoints() {
        return waypoints;
    }

    public boolean isBlocked() {
        return blocked;
    }

    public String getBlockageReason() {
        return blockageReason;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RouteSummary that)) return false;
        return Double.compare(that.distanceKm, distanceKm) == 0 &&
                Double.compare(that.estimatedTravelTimeMinutes, estimatedTravelTimeMinutes) == 0 &&
                blocked == that.blocked &&
                Objects.equals(origin, that.origin) &&
                Objects.equals(destination, that.destination);
    }

    @Override
    public int hashCode() {
        return Objects.hash(origin, destination, distanceKm, estimatedTravelTimeMinutes, blocked);
    }

    @Override
    public String toString() {
        return String.format("Route[%s -> %s: %.1f km, %.0f min, blocked=%b]", origin, destination, distanceKm, estimatedTravelTimeMinutes, blocked);
    }
}


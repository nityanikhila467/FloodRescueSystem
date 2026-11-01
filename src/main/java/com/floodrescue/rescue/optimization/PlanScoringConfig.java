package com.floodrescue.rescue.optimization;

import com.floodrescue.model.enums.Severity;

/**
 * Configurable weights and tuning parameters for candidate plan multi-objective scoring.
 */
public class PlanScoringConfig {

    private final double responseTimeWeight;
    private final double tripPenaltyWeight;
    private final double distanceWeight;
    private final double shelterCapacityWeight;
    private final int maxPermissibleTripsPerBoat;

    public PlanScoringConfig() {
        this(1.5, 20.0, 2.0, 15.0, 6);
    }

    public PlanScoringConfig(double responseTimeWeight, double tripPenaltyWeight,
                             double distanceWeight, double shelterCapacityWeight,
                             int maxPermissibleTripsPerBoat) {
        this.responseTimeWeight = Math.max(0.1, responseTimeWeight);
        this.tripPenaltyWeight = Math.max(0.0, tripPenaltyWeight);
        this.distanceWeight = Math.max(0.0, distanceWeight);
        this.shelterCapacityWeight = Math.max(0.0, shelterCapacityWeight);
        this.maxPermissibleTripsPerBoat = Math.max(1, maxPermissibleTripsPerBoat);
    }

    public double getSeverityMultiplier(Severity severity) {
        if (severity == null) return 1.0;
        return switch (severity) {
            case CRITICAL -> 2.5; // Highly urgent: response time penalty multiplied heavily
            case HIGH -> 1.8;
            case MEDIUM -> 1.2;
            case LOW -> 1.0;
        };
    }

    public double getResponseTimeWeight() {
        return responseTimeWeight;
    }

    public double getTripPenaltyWeight() {
        return tripPenaltyWeight;
    }

    public double getDistanceWeight() {
        return distanceWeight;
    }

    public double getShelterCapacityWeight() {
        return shelterCapacityWeight;
    }

    public int getMaxPermissibleTripsPerBoat() {
        return maxPermissibleTripsPerBoat;
    }
}


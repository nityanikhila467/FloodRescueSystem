package com.floodrescue.rescue.domain.value;

import java.util.Objects;

/**
 * Value object encapsulating multi-objective candidate scoring and explainability.
 * Uses a normalized penalty score where a lower total score indicates higher operational suitability.
 */
public final class PlanScore {

    private final double totalScore;
    private final double responseTimePenalty;
    private final double tripCountPenalty;
    private final double routeDistancePenalty;
    private final double shelterCapacityBonus;
    private final String scoringExplanation;

    public PlanScore(double totalScore, double responseTimePenalty, double tripCountPenalty,
                     double routeDistancePenalty, double shelterCapacityBonus, String scoringExplanation) {
        this.totalScore = totalScore;
        this.responseTimePenalty = responseTimePenalty;
        this.tripCountPenalty = tripCountPenalty;
        this.routeDistancePenalty = routeDistancePenalty;
        this.shelterCapacityBonus = shelterCapacityBonus;
        this.scoringExplanation = scoringExplanation != null ? scoringExplanation : "";
    }

    public static PlanScore of(double responseTime, int trips, double distanceKm, double remainingShelterRatio, double urgencyWeight) {
        // Base penalties
        double timePen = responseTime * 1.5 * urgencyWeight;
        double tripPen = (trips - 1) * 20.0;
        double distPen = distanceKm * 2.0;
        double shelterBonus = remainingShelterRatio * 15.0; // Higher remaining shelter capacity reduces penalty

        double total = Math.max(0.0, timePen + tripPen + distPen - shelterBonus);

        String explanation = String.format("Score: %.1f (Est. Response: %.0f min, %d Trip(s), Distance: %.1f km, Shelter Capacity Margin: %.0f%%)",
                total, responseTime, trips, distanceKm, remainingShelterRatio * 100.0);

        return new PlanScore(total, timePen, tripPen, distPen, shelterBonus, explanation);
    }

    public double getTotalScore() {
        return totalScore;
    }

    public double getResponseTimePenalty() {
        return responseTimePenalty;
    }

    public double getTripCountPenalty() {
        return tripCountPenalty;
    }

    public double getRouteDistancePenalty() {
        return routeDistancePenalty;
    }

    public double getShelterCapacityBonus() {
        return shelterCapacityBonus;
    }

    public String getScoringExplanation() {
        return scoringExplanation;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PlanScore planScore)) return false;
        return Double.compare(planScore.totalScore, totalScore) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalScore);
    }

    @Override
    public String toString() {
        return scoringExplanation;
    }
}


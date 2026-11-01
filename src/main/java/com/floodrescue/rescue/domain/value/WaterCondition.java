package com.floodrescue.rescue.domain.value;

import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Value object modeling hydrological conditions at the incident location.
 */
public final class WaterCondition {

    private final Double depthMeters; // null if unknown
    private final String currentSpeed; // e.g., CALM, MODERATE, RAPID, TORRENTIAL
    private final String waterTrend;    // e.g., RISING, STABLE, RECEDING

    public WaterCondition(Double depthMeters, String currentSpeed, String waterTrend) {
        if (depthMeters != null && (depthMeters < 0.0 || Double.isNaN(depthMeters))) {
            throw new IllegalArgumentException("Water depth cannot be negative or NaN");
        }
        this.depthMeters = depthMeters;
        this.currentSpeed = currentSpeed != null ? currentSpeed.trim().toUpperCase() : "UNKNOWN";
        this.waterTrend = waterTrend != null ? waterTrend.trim().toUpperCase() : "UNKNOWN";
    }

    public static WaterCondition unknown() {
        return new WaterCondition(null, "UNKNOWN", "UNKNOWN");
    }

    public OptionalDouble getDepthMeters() {
        return depthMeters != null ? OptionalDouble.of(depthMeters) : OptionalDouble.empty();
    }

    public Double getRawDepthMeters() {
        return depthMeters;
    }

    public String getCurrentSpeed() {
        return currentSpeed;
    }

    public String getWaterTrend() {
        return waterTrend;
    }

    public boolean isDangerousCurrent() {
        return "RAPID".equalsIgnoreCase(currentSpeed) || "TORRENTIAL".equalsIgnoreCase(currentSpeed);
    }

    public boolean isRising() {
        return "RISING".equalsIgnoreCase(waterTrend);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof WaterCondition that)) return false;
        return Objects.equals(depthMeters, that.depthMeters) &&
                Objects.equals(currentSpeed, that.currentSpeed) &&
                Objects.equals(waterTrend, that.waterTrend);
    }

    @Override
    public int hashCode() {
        return Objects.hash(depthMeters, currentSpeed, waterTrend);
    }

    @Override
    public String toString() {
        return "WaterCondition[depth=" + (depthMeters != null ? depthMeters + "m" : "Unknown") +
                ", current=" + currentSpeed + ", trend=" + waterTrend + "]";
    }
}


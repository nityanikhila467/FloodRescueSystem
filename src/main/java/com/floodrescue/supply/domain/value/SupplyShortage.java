package com.floodrescue.supply.domain.value;

import com.floodrescue.supply.domain.enums.SupplyItemType;

import java.util.Objects;

/**
 * Immutable value object quantifying a supply shortage where demand exceeds available inventory.
 * Guarantees mathematical consistency: shortageQuantity = max(0.0, requestedQuantity - availableQuantity).
 */
public final class SupplyShortage {

    private final SupplyItemType supplyItemType;
    private final double requestedQuantity;
    private final double availableQuantity;
    private final double shortageQuantity;
    private final String unit;

    public SupplyShortage(SupplyItemType supplyItemType,
                          double requestedQuantity,
                          double availableQuantity,
                          String unit) {
        if (supplyItemType == null) {
            throw new IllegalArgumentException("SupplyItemType cannot be null");
        }
        if (Double.isNaN(requestedQuantity) || Double.isInfinite(requestedQuantity) || requestedQuantity < 0.0) {
            throw new IllegalArgumentException("Requested quantity must be finite and non-negative: " + requestedQuantity);
        }
        if (Double.isNaN(availableQuantity) || Double.isInfinite(availableQuantity) || availableQuantity < 0.0) {
            throw new IllegalArgumentException("Available quantity must be finite and non-negative: " + availableQuantity);
        }

        this.supplyItemType = supplyItemType;
        this.requestedQuantity = requestedQuantity;
        this.availableQuantity = availableQuantity;
        this.shortageQuantity = Math.max(0.0, requestedQuantity - availableQuantity);
        this.unit = unit != null ? unit.trim() : supplyItemType.getDefaultUnit();
    }

    public static SupplyShortage of(SupplyItemType type, double requested, double available) {
        return new SupplyShortage(type, requested, available, type != null ? type.getDefaultUnit() : "units");
    }

    public SupplyItemType getSupplyItemType() {
        return supplyItemType;
    }

    public double getRequestedQuantity() {
        return requestedQuantity;
    }

    public double getAvailableQuantity() {
        return availableQuantity;
    }

    public double getShortageQuantity() {
        return shortageQuantity;
    }

    public String getUnit() {
        return unit;
    }

    public boolean hasShortage() {
        return shortageQuantity > 0.0;
    }

    public double getShortagePercentage() {
        if (requestedQuantity <= 0.0) return 0.0;
        return (shortageQuantity / requestedQuantity) * 100.0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SupplyShortage that)) return false;
        return Double.compare(that.requestedQuantity, requestedQuantity) == 0 &&
                Double.compare(that.availableQuantity, availableQuantity) == 0 &&
                Double.compare(that.shortageQuantity, shortageQuantity) == 0 &&
                supplyItemType == that.supplyItemType &&
                Objects.equals(unit, that.unit);
    }

    @Override
    public int hashCode() {
        return Objects.hash(supplyItemType, requestedQuantity, availableQuantity, shortageQuantity, unit);
    }

    @Override
    public String toString() {
        return "SupplyShortage{" +
                "item=" + supplyItemType +
                ", requested=" + String.format("%.1f", requestedQuantity) + " " + unit +
                ", available=" + String.format("%.1f", availableQuantity) + " " + unit +
                ", shortage=" + String.format("%.1f", shortageQuantity) + " " + unit +
                ", hasShortage=" + hasShortage() +
                '}';
    }
}


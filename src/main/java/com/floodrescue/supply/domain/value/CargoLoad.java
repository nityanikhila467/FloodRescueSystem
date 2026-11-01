package com.floodrescue.supply.domain.value;

import java.util.Objects;

/**
 * Immutable value object representing a proposed or loaded cargo payload on a delivery vehicle.
 * Ensures non-negative quantities and calculates or tracks total weight and volume.
 */
public final class CargoLoad {

    // Standard metric conversion constants for relief supplies
    public static final double FOOD_PACKET_WEIGHT_KG = 0.5;
    public static final double FOOD_PACKET_VOLUME_M3 = 0.001;

    public static final double WATER_LITRE_WEIGHT_KG = 1.0;
    public static final double WATER_LITRE_VOLUME_M3 = 0.001;

    public static final double MEDICAL_KIT_WEIGHT_KG = 2.0;
    public static final double MEDICAL_KIT_VOLUME_M3 = 0.008;

    private final int foodPackets;
    private final double waterLitres;
    private final int medicalKits;
    private final double totalWeightKg;
    private final double totalVolumeM3;

    public CargoLoad(int foodPackets, double waterLitres, int medicalKits, double totalWeightKg, double totalVolumeM3) {
        if (foodPackets < 0) {
            throw new IllegalArgumentException("Food packets cannot be negative: " + foodPackets);
        }
        if (Double.isNaN(waterLitres) || Double.isInfinite(waterLitres) || waterLitres < 0.0) {
            throw new IllegalArgumentException("Water litres must be a finite, non-negative quantity: " + waterLitres);
        }
        if (medicalKits < 0) {
            throw new IllegalArgumentException("Medical kits cannot be negative: " + medicalKits);
        }
        if (Double.isNaN(totalWeightKg) || Double.isInfinite(totalWeightKg) || totalWeightKg < 0.0) {
            throw new IllegalArgumentException("Total weight must be finite and non-negative: " + totalWeightKg);
        }
        if (Double.isNaN(totalVolumeM3) || Double.isInfinite(totalVolumeM3) || totalVolumeM3 < 0.0) {
            throw new IllegalArgumentException("Total volume must be finite and non-negative: " + totalVolumeM3);
        }

        this.foodPackets = foodPackets;
        this.waterLitres = waterLitres;
        this.medicalKits = medicalKits;
        this.totalWeightKg = totalWeightKg;
        this.totalVolumeM3 = totalVolumeM3;
    }

    /**
     * Factory method computing weight and volume from unit counts using standard packaging metrics.
     */
    public static CargoLoad compute(int foodPackets, double waterLitres, int medicalKits) {
        if (foodPackets < 0) {
            throw new IllegalArgumentException("Food packets cannot be negative: " + foodPackets);
        }
        if (Double.isNaN(waterLitres) || Double.isInfinite(waterLitres) || waterLitres < 0.0) {
            throw new IllegalArgumentException("Water litres must be a finite, non-negative quantity: " + waterLitres);
        }
        if (medicalKits < 0) {
            throw new IllegalArgumentException("Medical kits cannot be negative: " + medicalKits);
        }

        double weight = (foodPackets * FOOD_PACKET_WEIGHT_KG)
                + (waterLitres * WATER_LITRE_WEIGHT_KG)
                + (medicalKits * MEDICAL_KIT_WEIGHT_KG);

        double volume = (foodPackets * FOOD_PACKET_VOLUME_M3)
                + (waterLitres * WATER_LITRE_VOLUME_M3)
                + (medicalKits * MEDICAL_KIT_VOLUME_M3);

        return new CargoLoad(foodPackets, waterLitres, medicalKits, weight, volume);
    }

    public static CargoLoad empty() {
        return new CargoLoad(0, 0.0, 0, 0.0, 0.0);
    }

    public int getFoodPackets() {
        return foodPackets;
    }

    public double getWaterLitres() {
        return waterLitres;
    }

    public int getMedicalKits() {
        return medicalKits;
    }

    public double getTotalWeightKg() {
        return totalWeightKg;
    }

    public double getTotalVolumeM3() {
        return totalVolumeM3;
    }

    public boolean isEmpty() {
        return foodPackets == 0 && waterLitres == 0.0 && medicalKits == 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CargoLoad cargoLoad)) return false;
        return foodPackets == cargoLoad.foodPackets &&
                Double.compare(cargoLoad.waterLitres, waterLitres) == 0 &&
                medicalKits == cargoLoad.medicalKits &&
                Double.compare(cargoLoad.totalWeightKg, totalWeightKg) == 0 &&
                Double.compare(cargoLoad.totalVolumeM3, totalVolumeM3) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(foodPackets, waterLitres, medicalKits, totalWeightKg, totalVolumeM3);
    }

    @Override
    public String toString() {
        return "CargoLoad{" +
                "foodPackets=" + foodPackets + " pkts" +
                ", waterLitres=" + String.format("%.1f", waterLitres) + " L" +
                ", medicalKits=" + medicalKits + " kits" +
                ", totalWeight=" + String.format("%.1f", totalWeightKg) + " kg" +
                ", totalVolume=" + String.format("%.3f", totalVolumeM3) + " m³" +
                '}';
    }
}


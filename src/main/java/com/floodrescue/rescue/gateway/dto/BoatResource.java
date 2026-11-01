package com.floodrescue.rescue.gateway.dto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Read-only representation of a boat resource supplied by the Resource Management module.
 * Models capabilities and water suitability without creating heavy parallel entity graphs.
 */
public class BoatResource {

    private final String boatId;
    private final String name;
    private final String boatType; // e.g., INFLATABLE_IRB, RIGID_RIB, FLAT_BOTTOM_ALUMINUM, HEAVY_BARGE
    private final int passengerCapacity;
    private final double maxWaterSpeedKmh;
    private final double draftMeters;
    private final boolean swiftWaterCapable;
    private final List<String> equippedGear;
    private boolean available;

    public BoatResource(String boatId, String name, String boatType, int passengerCapacity,
                        double maxWaterSpeedKmh, double draftMeters, boolean swiftWaterCapable,
                        List<String> equippedGear, boolean available) {
        this.boatId = boatId;
        this.name = name;
        this.boatType = boatType;
        this.passengerCapacity = passengerCapacity;
        this.maxWaterSpeedKmh = maxWaterSpeedKmh;
        this.draftMeters = draftMeters;
        this.swiftWaterCapable = swiftWaterCapable;
        this.equippedGear = equippedGear != null ? Collections.unmodifiableList(new ArrayList<>(equippedGear)) : Collections.emptyList();
        this.available = available;
    }

    public String getBoatId() {
        return boatId;
    }

    public String getName() {
        return name;
    }

    public String getBoatType() {
        return boatType;
    }

    public int getPassengerCapacity() {
        return passengerCapacity;
    }

    public double getMaxWaterSpeedKmh() {
        return maxWaterSpeedKmh;
    }

    public double getDraftMeters() {
        return draftMeters;
    }

    public boolean isSwiftWaterCapable() {
        return swiftWaterCapable;
    }

    public List<String> getEquippedGear() {
        return equippedGear;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    @Override
    public String toString() {
        return String.format("Boat[%s - %s (%s, Cap: %d, Swift: %b, Avail: %b)]",
                boatId, name, boatType, passengerCapacity, swiftWaterCapable, available);
    }
}


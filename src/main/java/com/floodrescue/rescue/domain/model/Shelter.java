package com.floodrescue.rescue.domain.model;

import java.util.Objects;

/**
 * Domain entity representing an evacuation destination shelter.
 * Maintained with strict thread-safe capacity and occupancy accounting.
 */
public class Shelter {

    private final String shelterId;
    private final String name;
    private final int zoneId;
    private final String address;
    private final int totalCapacity;
    private int currentOccupancy;
    private int reservedCapacity;
    private boolean open;
    private final boolean medicalSupportAvailable;

    public Shelter(String shelterId, String name, int zoneId, String address,
                   int totalCapacity, int currentOccupancy, int reservedCapacity,
                   boolean open, boolean medicalSupportAvailable) {
        if (shelterId == null || shelterId.trim().isEmpty()) {
            throw new IllegalArgumentException("Shelter ID cannot be null or empty");
        }
        if (totalCapacity < 0) {
            throw new IllegalArgumentException("Total capacity cannot be negative");
        }
        this.shelterId = shelterId.trim();
        this.name = name != null ? name.trim() : "Unnamed Shelter";
        this.zoneId = zoneId;
        this.address = address != null ? address.trim() : "";
        this.totalCapacity = totalCapacity;
        this.currentOccupancy = Math.max(0, currentOccupancy);
        this.reservedCapacity = Math.max(0, reservedCapacity);
        this.open = open;
        this.medicalSupportAvailable = medicalSupportAvailable;
    }

    public synchronized int getRemainingCapacity() {
        if (!open) return 0;
        return Math.max(0, totalCapacity - (currentOccupancy + reservedCapacity));
    }

    public synchronized boolean canAccommodate(int peopleCount) {
        return open && getRemainingCapacity() >= peopleCount;
    }

    public synchronized boolean reserve(int count) {
        if (count <= 0) return true;
        if (!canAccommodate(count)) {
            return false;
        }
        this.reservedCapacity += count;
        return true;
    }

    public synchronized void releaseReservation(int count) {
        if (count <= 0) return;
        this.reservedCapacity = Math.max(0, this.reservedCapacity - count);
    }

    public synchronized void admit(int count) {
        if (count <= 0) return;
        this.currentOccupancy = Math.min(totalCapacity, this.currentOccupancy + count);
        this.reservedCapacity = Math.max(0, this.reservedCapacity - count);
    }

    public String getShelterId() {
        return shelterId;
    }

    public String getName() {
        return name;
    }

    public int getZoneId() {
        return zoneId;
    }

    public String getAddress() {
        return address;
    }

    public int getTotalCapacity() {
        return totalCapacity;
    }

    public synchronized int getCurrentOccupancy() {
        return currentOccupancy;
    }

    public synchronized int getReservedCapacity() {
        return reservedCapacity;
    }

    public boolean isOpen() {
        return open;
    }

    public synchronized void setOpen(boolean open) {
        this.open = open;
    }

    public boolean isMedicalSupportAvailable() {
        return medicalSupportAvailable;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Shelter shelter)) return false;
        return Objects.equals(shelterId, shelter.shelterId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(shelterId);
    }

    @Override
    public String toString() {
        return String.format("Shelter[%s - %s: Occupied=%d, Reserved=%d, Remaining=%d, Open=%b]",
                shelterId, name, currentOccupancy, reservedCapacity, getRemainingCapacity(), open);
    }
}


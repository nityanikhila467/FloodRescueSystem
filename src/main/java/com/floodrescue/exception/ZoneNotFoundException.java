package com.floodrescue.exception;

/**
 * Exception thrown when a report references a non-existent flood zone.
 */
public class ZoneNotFoundException extends RuntimeException {

    private final Integer zoneId;

    public ZoneNotFoundException(Integer zoneId) {
        super("Flood zone not found with ID: " + zoneId);
        this.zoneId = zoneId;
    }

    public Integer getZoneId() {
        return zoneId;
    }
}

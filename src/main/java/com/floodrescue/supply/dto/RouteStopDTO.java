package com.floodrescue.supply.dto;

/**
 * DTO representing an individual scheduled stop along an optimized multi-stop delivery route.
 */
public class RouteStopDTO {

    private int stopSequence;
    private String locationKey;
    private String locationName;
    private String stopType; // SOURCE_DEPOT, DEPOT_PICKUP, ZONE_DELIVERY
    private Integer zoneId;
    private Long depotId;
    private double legDistanceKm;
    private double legTravelTimeMinutes;
    private double cumulativeDistanceKm;
    private double cumulativeTravelTimeMinutes;
    private String pathDescription;
    private String actionSummary;

    public RouteStopDTO() {
    }

    public RouteStopDTO(int stopSequence, String locationKey, String locationName, String stopType,
                        Integer zoneId, Long depotId, double legDistanceKm, double legTravelTimeMinutes,
                        double cumulativeDistanceKm, double cumulativeTravelTimeMinutes,
                        String pathDescription, String actionSummary) {
        this.stopSequence = stopSequence;
        this.locationKey = locationKey;
        this.locationName = locationName;
        this.stopType = stopType;
        this.zoneId = zoneId;
        this.depotId = depotId;
        this.legDistanceKm = legDistanceKm;
        this.legTravelTimeMinutes = legTravelTimeMinutes;
        this.cumulativeDistanceKm = cumulativeDistanceKm;
        this.cumulativeTravelTimeMinutes = cumulativeTravelTimeMinutes;
        this.pathDescription = pathDescription;
        this.actionSummary = actionSummary;
    }

    public int getStopSequence() {
        return stopSequence;
    }

    public void setStopSequence(int stopSequence) {
        this.stopSequence = stopSequence;
    }

    public String getLocationKey() {
        return locationKey;
    }

    public void setLocationKey(String locationKey) {
        this.locationKey = locationKey;
    }

    public String getLocationName() {
        return locationName;
    }

    public void setLocationName(String locationName) {
        this.locationName = locationName;
    }

    public String getStopType() {
        return stopType;
    }

    public void setStopType(String stopType) {
        this.stopType = stopType;
    }

    public Integer getZoneId() {
        return zoneId;
    }

    public void setZoneId(Integer zoneId) {
        this.zoneId = zoneId;
    }

    public Long getDepotId() {
        return depotId;
    }

    public void setDepotId(Long depotId) {
        this.depotId = depotId;
    }

    public double getLegDistanceKm() {
        return legDistanceKm;
    }

    public void setLegDistanceKm(double legDistanceKm) {
        this.legDistanceKm = legDistanceKm;
    }

    public double getLegTravelTimeMinutes() {
        return legTravelTimeMinutes;
    }

    public void setLegTravelTimeMinutes(double legTravelTimeMinutes) {
        this.legTravelTimeMinutes = legTravelTimeMinutes;
    }

    public double getCumulativeDistanceKm() {
        return cumulativeDistanceKm;
    }

    public void setCumulativeDistanceKm(double cumulativeDistanceKm) {
        this.cumulativeDistanceKm = cumulativeDistanceKm;
    }

    public double getCumulativeTravelTimeMinutes() {
        return cumulativeTravelTimeMinutes;
    }

    public void setCumulativeTravelTimeMinutes(double cumulativeTravelTimeMinutes) {
        this.cumulativeTravelTimeMinutes = cumulativeTravelTimeMinutes;
    }

    public String getPathDescription() {
        return pathDescription;
    }

    public void setPathDescription(String pathDescription) {
        this.pathDescription = pathDescription;
    }

    public String getActionSummary() {
        return actionSummary;
    }

    public void setActionSummary(String actionSummary) {
        this.actionSummary = actionSummary;
    }
}


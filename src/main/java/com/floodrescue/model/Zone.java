package com.floodrescue.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Predefined Flood-Affected Zone JPA Entity.
 * Reference: SRS Section 2.4 (A1), Section 3.1 (F1), Master Prompt Section 4.1
 */
@Entity
@Table(name = "zones")
public class Zone {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "zone_id")
    private Integer zoneId;

    @Column(name = "zone_name", nullable = false, unique = true, length = 100)
    private String zoneName;

    @Column(name = "risk_level", length = 20)
    private String riskLevel = "MEDIUM";

    @Column(name = "population", nullable = false)
    private int population = 0;

    @Column(name = "water_level", nullable = false)
    private double waterLevel = 0.0;

    /**
     * In-memory requests association for OOP encapsulation.
     * Marked @Transient and @JsonIgnore to avoid duplicate JPA ownership,
     * performance overhead, and JSON recursion loops.
     */
    @Transient
    @JsonIgnore
    private final List<EmergencyRequest> requests = new ArrayList<>();

    public Zone() {
    }

    public Zone(String zoneName, String riskLevel) {
        this.zoneName = zoneName;
        this.riskLevel = riskLevel;
    }

    public Zone(Integer zoneId, String zoneName, String riskLevel) {
        this.zoneId = zoneId;
        this.zoneName = zoneName;
        this.riskLevel = riskLevel;
    }

    public Zone(String zoneName, String riskLevel, int population, double waterLevel) {
        this.zoneName = zoneName;
        this.riskLevel = riskLevel;
        setPopulation(population);
        setWaterLevel(waterLevel);
    }

    public Zone(Integer zoneId, String zoneName, String riskLevel, int population, double waterLevel) {
        this.zoneId = zoneId;
        this.zoneName = zoneName;
        this.riskLevel = riskLevel;
        setPopulation(population);
        setWaterLevel(waterLevel);
    }

    /**
     * Associates a request with this zone, preventing duplicate additions.
     */
    public void addRequest(EmergencyRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request cannot be null");
        }
        if (!this.requests.contains(request)) {
            this.requests.add(request);
            if (request.getZone() != this) {
                request.setZone(this);
            }
        }
    }

    /**
     * Returns an unmodifiable defensive view of the zone's requests.
     */
    public List<EmergencyRequest> getRequests() {
        return Collections.unmodifiableList(requests);
    }

    public Integer getZoneId() {
        return zoneId;
    }

    public void setZoneId(Integer zoneId) {
        this.zoneId = zoneId;
    }

    public String getZoneName() {
        return zoneName;
    }

    public void setZoneName(String zoneName) {
        this.zoneName = zoneName;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel) {
        this.riskLevel = riskLevel;
    }

    public int getPopulation() {
        return population;
    }

    public void setPopulation(int population) {
        if (population < 0) {
            throw new IllegalArgumentException("Population cannot be negative: " + population);
        }
        this.population = population;
    }

    public double getWaterLevel() {
        return waterLevel;
    }

    public void setWaterLevel(double waterLevel) {
        if (Double.isNaN(waterLevel) || Double.isInfinite(waterLevel) || waterLevel < 0.0) {
            throw new IllegalArgumentException("Water level must be a finite, non-negative number: " + waterLevel);
        }
        this.waterLevel = waterLevel;
    }

    @Override
    public String toString() {
        return "Zone{" +
                "zoneId=" + zoneId +
                ", zoneName='" + zoneName + '\'' +
                ", riskLevel='" + riskLevel + '\'' +
                ", population=" + population +
                ", waterLevel=" + waterLevel +
                '}';
    }
}

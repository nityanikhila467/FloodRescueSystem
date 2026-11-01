package com.floodrescue.ml.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * JSON request DTO for the Python ML severity prediction microservice.
 * Matches ml-service/app.py contract.
 */
public class MLPredictionRequestDTO {

    @JsonProperty("people_affected")
    private int peopleAffected = 1;

    @JsonProperty("immediate_danger")
    private boolean immediateDanger = false;

    @JsonProperty("request_type")
    private String requestType;

    @JsonProperty("zone_id")
    private Integer zoneId;

    @JsonProperty("water_level")
    private Double waterLevel;

    @JsonProperty("hours_since_last_meal")
    private Integer hoursSinceLastMeal;

    @JsonProperty("hours_since_last_drink")
    private Integer hoursSinceLastDrink;

    public MLPredictionRequestDTO() {
    }

    public MLPredictionRequestDTO(int peopleAffected, boolean immediateDanger) {
        this.peopleAffected = peopleAffected;
        this.immediateDanger = immediateDanger;
    }

    public MLPredictionRequestDTO(int peopleAffected, boolean immediateDanger, String requestType, Integer zoneId, Double waterLevel) {
        this.peopleAffected = peopleAffected;
        this.immediateDanger = immediateDanger;
        this.requestType = requestType;
        this.zoneId = zoneId;
        this.waterLevel = waterLevel;
    }

    public int getPeopleAffected() {
        return peopleAffected;
    }

    public void setPeopleAffected(int peopleAffected) {
        this.peopleAffected = peopleAffected;
    }

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    public void setImmediateDanger(boolean immediateDanger) {
        this.immediateDanger = immediateDanger;
    }

    public String getRequestType() {
        return requestType;
    }

    public void setRequestType(String requestType) {
        this.requestType = requestType;
    }

    public Integer getZoneId() {
        return zoneId;
    }

    public void setZoneId(Integer zoneId) {
        this.zoneId = zoneId;
    }

    public Double getWaterLevel() {
        return waterLevel;
    }

    public void setWaterLevel(Double waterLevel) {
        this.waterLevel = waterLevel;
    }

    public Integer getHoursSinceLastMeal() {
        return hoursSinceLastMeal;
    }

    public void setHoursSinceLastMeal(Integer hoursSinceLastMeal) {
        this.hoursSinceLastMeal = hoursSinceLastMeal;
    }

    public Integer getHoursSinceLastDrink() {
        return hoursSinceLastDrink;
    }

    public void setHoursSinceLastDrink(Integer hoursSinceLastDrink) {
        this.hoursSinceLastDrink = hoursSinceLastDrink;
    }
}

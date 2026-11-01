package com.floodrescue.model;

import com.floodrescue.model.enums.RequestType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * Food emergency request subtype.
 * Subclass columns must allow NULL in SINGLE_TABLE inheritance.
 */
@Entity
@DiscriminatorValue("FOOD")
public class FoodRequest extends EmergencyRequest {

    @Column(name = "food_packets_required")
    private int foodPacketsRequired = 1;

    @Column(name = "hours_since_last_meal")
    private int hoursSinceLastMeal = 0;

    @Column(name = "dietary_restrictions")
    private String dietaryRestrictions;

    public FoodRequest() {
        super(RequestType.FOOD);
    }

    public FoodRequest(int foodPacketsRequired, int hoursSinceLastMeal, String dietaryRestrictions) {
        super(RequestType.FOOD);
        setFoodPacketsRequired(foodPacketsRequired);
        setHoursSinceLastMeal(hoursSinceLastMeal);
        this.dietaryRestrictions = dietaryRestrictions;
    }

    @Override
    public String getRequestTypeLabel() {
        return "FOOD";
    }

    public int getFoodPacketsRequired() {
        return foodPacketsRequired;
    }

    public void setFoodPacketsRequired(int foodPacketsRequired) {
        if (foodPacketsRequired < 0) {
            throw new IllegalArgumentException("Food packets required cannot be negative: " + foodPacketsRequired);
        }
        this.foodPacketsRequired = foodPacketsRequired;
    }

    public int getHoursSinceLastMeal() {
        return hoursSinceLastMeal;
    }

    public void setHoursSinceLastMeal(int hoursSinceLastMeal) {
        if (hoursSinceLastMeal < 0) {
            throw new IllegalArgumentException("Hours since last meal cannot be negative: " + hoursSinceLastMeal);
        }
        this.hoursSinceLastMeal = hoursSinceLastMeal;
    }

    public String getDietaryRestrictions() {
        return dietaryRestrictions;
    }

    public void setDietaryRestrictions(String dietaryRestrictions) {
        this.dietaryRestrictions = dietaryRestrictions;
    }

    @Override
    public String getSpecificDetails() {
        return "Food Packets: " + foodPacketsRequired +
                ", Hours Since Last Meal: " + hoursSinceLastMeal +
                (dietaryRestrictions != null ? ", Dietary: " + dietaryRestrictions : "");
    }

    @Override
    public void setSpecificDetails(String details) {
        this.dietaryRestrictions = details;
    }
}

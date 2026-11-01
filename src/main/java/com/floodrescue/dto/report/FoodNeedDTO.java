package com.floodrescue.dto.report;

/**
 * Type-specific details for a Food emergency request.
 */
public class FoodNeedDTO {
    private int foodPacketsRequired = 1;
    private int hoursSinceLastMeal = 0;
    private String dietaryRestrictions;

    public FoodNeedDTO() {
    }

    public FoodNeedDTO(int foodPacketsRequired, int hoursSinceLastMeal, String dietaryRestrictions) {
        this.foodPacketsRequired = foodPacketsRequired;
        this.hoursSinceLastMeal = hoursSinceLastMeal;
        this.dietaryRestrictions = dietaryRestrictions;
    }

    public int getFoodPacketsRequired() {
        return foodPacketsRequired;
    }

    public void setFoodPacketsRequired(int foodPacketsRequired) {
        this.foodPacketsRequired = foodPacketsRequired;
    }

    public int getHoursSinceLastMeal() {
        return hoursSinceLastMeal;
    }

    public void setHoursSinceLastMeal(int hoursSinceLastMeal) {
        this.hoursSinceLastMeal = hoursSinceLastMeal;
    }

    public String getDietaryRestrictions() {
        return dietaryRestrictions;
    }

    public void setDietaryRestrictions(String dietaryRestrictions) {
        this.dietaryRestrictions = dietaryRestrictions;
    }
}

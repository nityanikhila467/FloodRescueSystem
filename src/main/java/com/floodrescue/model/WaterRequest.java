package com.floodrescue.model;

import com.floodrescue.model.enums.RequestType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * Water emergency request subtype.
 * Subclass columns must allow NULL in SINGLE_TABLE inheritance.
 */
@Entity
@DiscriminatorValue("WATER")
public class WaterRequest extends EmergencyRequest {

    @Column(name = "water_litres_required")
    private Double waterLitresRequired = 5.0;

    public WaterRequest() {
        super(RequestType.WATER);
    }

    public WaterRequest(double waterLitresRequired) {
        super(RequestType.WATER);
        setWaterLitresRequired(waterLitresRequired);
    }

    @Override
    public String getRequestTypeLabel() {
        return "WATER";
    }

    public Double getWaterLitresRequired() {
        return waterLitresRequired;
    }

    public void setWaterLitresRequired(Double waterLitresRequired) {
        if (waterLitresRequired != null && (Double.isNaN(waterLitresRequired) || Double.isInfinite(waterLitresRequired) || waterLitresRequired < 0.0)) {
            throw new IllegalArgumentException("Water litres required must be a finite, non-negative number: " + waterLitresRequired);
        }
        this.waterLitresRequired = waterLitresRequired;
    }

    @Override
    public String getSpecificDetails() {
        return "Clean Water: " + waterLitresRequired + " Litres";
    }

    @Override
    public void setSpecificDetails(String details) {
        try {
            this.waterLitresRequired = Double.parseDouble(details.replaceAll("[^0.0-9.]", ""));
        } catch (Exception e) {
            this.waterLitresRequired = 5.0;
        }
    }
}

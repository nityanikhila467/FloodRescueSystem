package com.floodrescue.dto.report;

/**
 * Type-specific details for a Water emergency request.
 */
public class WaterNeedDTO {
    private double waterLitresRequired = 5.0;

    public WaterNeedDTO() {
    }

    public WaterNeedDTO(double waterLitresRequired) {
        this.waterLitresRequired = waterLitresRequired;
    }

    public double getWaterLitresRequired() {
        return waterLitresRequired;
    }

    public void setWaterLitresRequired(double waterLitresRequired) {
        this.waterLitresRequired = waterLitresRequired;
    }
}

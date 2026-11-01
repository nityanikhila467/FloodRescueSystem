package com.floodrescue.rescue.dto;

/**
 * Geometric position and description of an active operational asset marker on the Operations Map canvas.
 */
public class MapMarkerPositionDTO {

    private double x;
    private double y;
    private String stage;
    private String stageLabel;
    private String description;

    public MapMarkerPositionDTO() {
    }

    public MapMarkerPositionDTO(double x, double y, String stage, String stageLabel, String description) {
        this.x = x;
        this.y = y;
        this.stage = stage;
        this.stageLabel = stageLabel;
        this.description = description;
    }

    public double getX() {
        return x;
    }

    public void setX(double x) {
        this.x = x;
    }

    public double getY() {
        return y;
    }

    public void setY(double y) {
        this.y = y;
    }

    public String getStage() {
        return stage;
    }

    public void setStage(String stage) {
        this.stage = stage;
    }

    public String getStageLabel() {
        return stageLabel;
    }

    public void setStageLabel(String stageLabel) {
        this.stageLabel = stageLabel;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}


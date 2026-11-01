package com.floodrescue.ml.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * JSON response DTO returned by the Python ML severity prediction microservice.
 * Matches ml-service/app.py contract.
 */
public class MLPredictionResponseDTO {

    private String severity;
    private Double confidence;
    private String status;

    @JsonProperty("model_version")
    private String modelVersion;

    public MLPredictionResponseDTO() {
    }

    public MLPredictionResponseDTO(String severity, Double confidence, String status, String modelVersion) {
        this.severity = severity;
        this.confidence = confidence;
        this.status = status;
        this.modelVersion = modelVersion;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public Double getConfidence() {
        return confidence;
    }

    public void setConfidence(Double confidence) {
        this.confidence = confidence;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public void setModelVersion(String modelVersion) {
        this.modelVersion = modelVersion;
    }
}

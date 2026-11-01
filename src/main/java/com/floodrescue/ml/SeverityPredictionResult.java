package com.floodrescue.ml;

import com.floodrescue.model.enums.Severity;

/**
 * Result of an ML severity prediction attempt.
 * Encapsulates success outcome or failure diagnosis without throwing network exceptions to callers.
 */
public class SeverityPredictionResult {

    private final boolean success;
    private final Severity severity;
    private final Double confidence;
    private final String modelVersion;
    private final String errorMessage;

    private SeverityPredictionResult(boolean success, Severity severity, Double confidence, String modelVersion, String errorMessage) {
        this.success = success;
        this.severity = severity;
        this.confidence = confidence;
        this.modelVersion = modelVersion;
        this.errorMessage = errorMessage;
    }

    public static SeverityPredictionResult success(Severity severity, Double confidence, String modelVersion) {
        return new SeverityPredictionResult(true, severity, confidence, modelVersion, null);
    }

    public static SeverityPredictionResult failure(String errorMessage) {
        return new SeverityPredictionResult(false, null, null, null, errorMessage);
    }

    public boolean isSuccess() {
        return success;
    }

    public Severity getSeverity() {
        return severity;
    }

    public Double getConfidence() {
        return confidence;
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    @Override
    public String toString() {
        return "SeverityPredictionResult{" +
                "success=" + success +
                ", severity=" + severity +
                ", confidence=" + confidence +
                ", modelVersion='" + modelVersion + '\'' +
                ", errorMessage='" + errorMessage + '\'' +
                '}';
    }
}

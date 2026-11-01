package com.floodrescue.ml;

import com.floodrescue.model.EmergencyRequest;

/**
 * Replaceable interface for machine-learning severity estimation.
 * Reference: SRS Section 3.1 (F8), Section 3.2 (ML Interface), Person 1 Master Prompt Section 6.1
 */
public interface SeverityPredictor {

    /**
     * Predicts the severity category (CRITICAL, HIGH, MEDIUM, LOW) for an emergency request.
     *
     * @param request the emergency request to evaluate
     * @return a SeverityPredictionResult containing the predicted severity or failure diagnostics
     */
    SeverityPredictionResult predictSeverity(EmergencyRequest request);
}

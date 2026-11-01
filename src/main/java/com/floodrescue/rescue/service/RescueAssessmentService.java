package com.floodrescue.rescue.service;

import com.floodrescue.rescue.domain.model.RescueAssessment;

import java.util.List;
import java.util.Optional;

/**
 * Service managing append-only RescueAssessment intelligence built from Emergency Reporting requests.
 */
public interface RescueAssessmentService {

    /**
     * Ingests an EmergencyRequest from Person 1 and synthesizes a structured RescueAssessment.
     * Preserves unknown values and generates an incremented version if updated.
     */
    RescueAssessment assessRequest(Long requestId);

    /**
     * Retrieves the most recent assessment for an emergency request.
     */
    Optional<RescueAssessment> getLatestAssessment(Long requestId);

    /**
     * Retrieves the complete append-only assessment version history for an emergency request.
     */
    List<RescueAssessment> getAssessmentHistory(Long requestId);

    /**
     * Records a revised tactical field assessment with updated water conditions or headcount.
     */
    RescueAssessment recordUpdatedAssessment(Long requestId, Integer peopleToRescue, Integer injured,
                                            Integer children, Integer elderly, Integer mobilityLimited,
                                            Integer criticalMedical, Double waterDepth, String currentSpeed,
                                            String waterTrend, boolean shelterRequired, String notes);
}


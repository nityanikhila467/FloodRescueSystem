package com.floodrescue.rescue.service;

import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.optimization.OptimizationResult;

import java.util.List;
import java.util.Optional;

/**
 * Service orchestrating plan generation, feasibility optimization, two-phase reservation,
 * and plan approval workflows.
 */
public interface RescuePlanningService {

    /**
     * Generates, scores, and ranks candidate rescue plans for a given emergency request.
     * Persists candidate plans and returns the optimization result.
     */
    OptimizationResult generatePlansForRequest(Long requestId);

    /**
     * Generates, scores, and ranks candidate rescue plans starting from a specified depot node.
     *
     * @param requestId emergency request identifier
     * @param startNode departure depot node (e.g. "Depot 1")
     */
    default OptimizationResult generatePlansForRequest(Long requestId, String startNode) {
        return generatePlansForRequest(requestId);
    }

    /**
     * Re-verifies resource reservations at approval time, locks resources, approves the plan,
     * transitions request status to ASSIGNED, and creates the field mission.
     *
     * @param planId ID of the plan to approve
     * @param actor  authorizing operator
     * @return approved RescuePlan
     */
    RescuePlan approvePlan(String planId, String actor);

    /**
     * Expires unapproved plans for a request and generates a fresh set of candidate plans.
     */
    OptimizationResult regeneratePlans(Long requestId, String reason);

    /**
     * Retrieves all plans generated for a request.
     */
    List<RescuePlan> getPlansForRequest(Long requestId);

    /**
     * Retrieves an individual plan by ID.
     */
    Optional<RescuePlan> getPlanById(String planId);
}


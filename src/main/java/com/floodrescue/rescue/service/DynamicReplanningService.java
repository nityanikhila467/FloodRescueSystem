package com.floodrescue.rescue.service;

import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.dto.DynamicReplanningResultDTO;
import com.floodrescue.rescue.gateway.dto.ReplanningEvent;

import java.util.Set;

/**
 * Service managing dynamic condition change events, unapproved plan expiration,
 * active mission blockage, and constraint-based replanning proposals.
 * Reference: SRS Section 3.1 (F19, F20, F21), Section 3.3 (U5), Phase 5
 */
public interface DynamicReplanningService {

    /**
     * Ingests and processes a dynamic condition change event received through the SpecialCasesGateway.
     * Idempotently ignores duplicate events.
     * Expire unapproved plans affected by the condition.
     * Blocks active missions affected by the condition without silently altering them.
     * Generates a revised plan proposal or an explicit "no feasible plan" result.
     *
     * @param event condition change notification with source, timestamp, and reason
     * @return structured replanning result
     */
    DynamicReplanningResultDTO processConditionChange(ReplanningEvent event);

    /**
     * Operator explicitly approves a revised plan proposal for an affected/blocked operation.
     * Atomically reserves resources/shelter for the new plan, releases the reserved resources
     * of the superseded plan, updates the blocked mission, and resumes field operations.
     * Records full audit trail events in the request history.
     *
     * @param revisedPlanId ID of the generated revised plan
     * @param actor         authorized dispatcher or commander
     * @return the approved RescuePlan
     */
    RescuePlan approveRevisedPlan(String revisedPlanId, String actor);

    /**
     * Retrieves currently active blocked waterway edges.
     */
    Set<String> getActiveBlockedEdges();

    /**
     * Clears all simulated conditions and resets dynamic state.
     */
    void resetDynamicConditions();

    /**
     * Retrieves the replanning result for an event, if previously processed.
     */
    DynamicReplanningResultDTO getReplanningResult(String eventId);
}

package com.floodrescue.rescue.optimization;

import com.floodrescue.rescue.domain.model.RescuePlan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Result returned by RescuePlanOptimizer containing ranked candidate plans,
 * rejected alternatives with constraint explanations, and explicit no-feasible-plan handling.
 */
public class OptimizationResult {

    private final Long requestId;
    private final RescuePlan recommendedPlan; // null if no plan is feasible
    private final List<RescuePlan> feasiblePlans;
    private final List<RescuePlan> rejectedPlans;
    private final boolean feasible;
    private final String noFeasiblePlanExplanation;

    public OptimizationResult(Long requestId, RescuePlan recommendedPlan,
                              List<RescuePlan> feasiblePlans, List<RescuePlan> rejectedPlans,
                              String noFeasiblePlanExplanation) {
        this.requestId = requestId;
        this.recommendedPlan = recommendedPlan;
        this.feasiblePlans = feasiblePlans != null ? Collections.unmodifiableList(new ArrayList<>(feasiblePlans)) : Collections.emptyList();
        this.rejectedPlans = rejectedPlans != null ? Collections.unmodifiableList(new ArrayList<>(rejectedPlans)) : Collections.emptyList();
        this.feasible = recommendedPlan != null;
        this.noFeasiblePlanExplanation = noFeasiblePlanExplanation != null ? noFeasiblePlanExplanation : "";
    }

    public static OptimizationResult noFeasiblePlan(Long requestId, List<RescuePlan> rejectedPlans, String explanation) {
        return new OptimizationResult(requestId, null, Collections.emptyList(), rejectedPlans, explanation);
    }

    public Long getRequestId() {
        return requestId;
    }

    public Optional<RescuePlan> getRecommendedPlan() {
        return Optional.ofNullable(recommendedPlan);
    }

    public List<RescuePlan> getFeasiblePlans() {
        return feasiblePlans;
    }

    public List<RescuePlan> getRejectedPlans() {
        return rejectedPlans;
    }

    public boolean isFeasible() {
        return feasible;
    }

    public String getNoFeasiblePlanExplanation() {
        return noFeasiblePlanExplanation;
    }

    @Override
    public String toString() {
        if (feasible) {
            return String.format("OptimizationResult[Req#%d: Recommended=%s, FeasibleCount=%d, RejectedCount=%d]",
                    requestId, recommendedPlan.getPlanId(), feasiblePlans.size(), rejectedPlans.size());
        }
        return String.format("OptimizationResult[Req#%d: NO FEASIBLE PLAN - %s (RejectedCount=%d)]",
                requestId, noFeasiblePlanExplanation, rejectedPlans.size());
    }
}


package com.floodrescue.rescue.dto;

import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.optimization.OptimizationResult;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * REST transfer object presenting the full algorithmic optimization result:
 * - Recommended optimal plan (highest score, fastest response time)
 * - Alternative feasible plans
 * - Infeasible / rejected plans with specific constraint failure explanations
 * - Clear "no feasible plan" explanation if zero plans are viable
 */
public class OptimizationResultDTO {

    private Long requestId;
    private boolean feasible;
    private RescuePlanDTO recommendedPlan;
    private List<RescuePlanDTO> feasiblePlans;
    private List<RescuePlanDTO> alternativePlans;
    private List<RescuePlanDTO> rejectedPlans;
    private String noFeasiblePlanExplanation;

    public OptimizationResultDTO() {
    }

    public static OptimizationResultDTO fromDomain(OptimizationResult result) {
        if (result == null) return null;

        OptimizationResultDTO dto = new OptimizationResultDTO();
        dto.requestId = result.getRequestId();
        dto.feasible = result.isFeasible();
        dto.noFeasiblePlanExplanation = result.getNoFeasiblePlanExplanation();

        dto.recommendedPlan = result.getRecommendedPlan().map(RescuePlanDTO::fromDomain).orElse(null);

        List<RescuePlanDTO> allFeasible = new ArrayList<>();
        List<RescuePlanDTO> alternatives = new ArrayList<>();

        if (result.getFeasiblePlans() != null) {
            for (RescuePlan p : result.getFeasiblePlans()) {
                RescuePlanDTO pDto = RescuePlanDTO.fromDomain(p);
                allFeasible.add(pDto);
                if (dto.recommendedPlan != null && !p.getPlanId().equals(dto.recommendedPlan.getPlanId())) {
                    alternatives.add(pDto);
                }
            }
        }
        dto.feasiblePlans = allFeasible;
        dto.alternativePlans = alternatives;

        List<RescuePlanDTO> rejected = new ArrayList<>();
        if (result.getRejectedPlans() != null) {
            for (RescuePlan p : result.getRejectedPlans()) {
                rejected.add(RescuePlanDTO.fromDomain(p));
            }
        }
        dto.rejectedPlans = rejected;

        return dto;
    }

    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }

    public boolean isFeasible() { return feasible; }
    public void setFeasible(boolean feasible) { this.feasible = feasible; }

    public RescuePlanDTO getRecommendedPlan() { return recommendedPlan; }
    public void setRecommendedPlan(RescuePlanDTO recommendedPlan) { this.recommendedPlan = recommendedPlan; }

    public List<RescuePlanDTO> getFeasiblePlans() { return feasiblePlans; }
    public void setFeasiblePlans(List<RescuePlanDTO> feasiblePlans) { this.feasiblePlans = feasiblePlans; }

    public List<RescuePlanDTO> getAlternativePlans() { return alternativePlans; }
    public void setAlternativePlans(List<RescuePlanDTO> alternativePlans) { this.alternativePlans = alternativePlans; }

    public List<RescuePlanDTO> getRejectedPlans() { return rejectedPlans; }
    public void setRejectedPlans(List<RescuePlanDTO> rejectedPlans) { this.rejectedPlans = rejectedPlans; }

    public String getNoFeasiblePlanExplanation() { return noFeasiblePlanExplanation; }
    public void setNoFeasiblePlanExplanation(String noFeasiblePlanExplanation) { this.noFeasiblePlanExplanation = noFeasiblePlanExplanation; }
}


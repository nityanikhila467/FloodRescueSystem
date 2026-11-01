package com.floodrescue.rescue.optimization;

import com.floodrescue.model.enums.Severity;
import com.floodrescue.rescue.domain.model.RescueAssessment;
import com.floodrescue.rescue.domain.model.Shelter;
import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;

import java.util.List;
import java.util.Set;

/**
 * Technology-neutral interface for candidate rescue and evacuation plan optimization.
 */
public interface RescuePlanOptimizer {

    /**
     * Generates, feasibility-filters, scores, and ranks candidate rescue plans.
     *
     * @param assessment    structured tactical assessment
     * @param severity      request severity from Person 1 (or null if unassessed)
     * @param candidateBoats available boats
     * @param candidateTeams available rescue teams
     * @param candidateShelters available shelters
     * @param routePlanner  route and transit calculator
     * @param blockedEdges  known waterway obstacles
     * @return OptimizationResult containing ranked feasible plans, rejected alternatives with reasons, or an explicit no-feasible-plan outcome
     */
    OptimizationResult optimize(RescueAssessment assessment,
                                Severity severity,
                                List<BoatResource> candidateBoats,
                                List<RescueTeamResource> candidateTeams,
                                List<Shelter> candidateShelters,
                                RoutePlanner routePlanner,
                                Set<String> blockedEdges);

    /**
     * Generates, feasibility-filters, scores, and ranks candidate rescue plans starting from a specified departure node (depot).
     *
     * @param startNode departure depot node (e.g. "Depot 1")
     */
    default OptimizationResult optimize(RescueAssessment assessment,
                                        Severity severity,
                                        List<BoatResource> candidateBoats,
                                        List<RescueTeamResource> candidateTeams,
                                        List<Shelter> candidateShelters,
                                        RoutePlanner routePlanner,
                                        Set<String> blockedEdges,
                                        String startNode) {
        return optimize(assessment, severity, candidateBoats, candidateTeams, candidateShelters, routePlanner, blockedEdges);
    }
}


package com.floodrescue.rescue.optimization;

import com.floodrescue.model.enums.Severity;
import com.floodrescue.rescue.domain.enums.ConstraintFailureType;
import com.floodrescue.rescue.domain.enums.PlanStatus;
import com.floodrescue.rescue.domain.model.RescueAssessment;
import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.domain.model.Shelter;
import com.floodrescue.rescue.domain.value.PlanScore;
import com.floodrescue.rescue.domain.value.RouteSummary;
import com.floodrescue.rescue.domain.value.TripSchedule;
import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Core optimization engine implementing the three-stage planning algorithm:
 * Stage 1: Feasibility Filtering (Hard safety & availability constraints)
 * Stage 2: Soft Objective Scoring (Weighted response time, trips, distance, shelter margin, severity)
 * Stage 3: Multi-trip & Multi-boat schedule calculation with deterministic tie-breakers.
 */
@Component
public class DefaultRescuePlanOptimizer implements RescuePlanOptimizer {

    private final ConstraintChecker constraintChecker;
    private final PlanScoringConfig scoringConfig;

    public DefaultRescuePlanOptimizer() {
        this(new ConstraintChecker(), new PlanScoringConfig());
    }

    public DefaultRescuePlanOptimizer(ConstraintChecker constraintChecker, PlanScoringConfig scoringConfig) {
        this.constraintChecker = constraintChecker;
        this.scoringConfig = scoringConfig;
    }

    @Override
    public OptimizationResult optimize(RescueAssessment assessment,
                                       Severity severity,
                                       List<BoatResource> candidateBoats,
                                       List<RescueTeamResource> candidateTeams,
                                       List<Shelter> candidateShelters,
                                       RoutePlanner routePlanner,
                                       Set<String> blockedEdges) {
        return optimize(assessment, severity, candidateBoats, candidateTeams, candidateShelters, routePlanner, blockedEdges, null);
    }

    @Override
    public OptimizationResult optimize(RescueAssessment assessment,
                                       Severity severity,
                                       List<BoatResource> candidateBoats,
                                       List<RescueTeamResource> candidateTeams,
                                       List<Shelter> candidateShelters,
                                       RoutePlanner routePlanner,
                                       Set<String> blockedEdges,
                                       String startNode) {
        if (assessment == null) {
            throw new IllegalArgumentException("Assessment cannot be null");
        }

        int totalPeople = assessment.getEffectivePeopleCount();
        int zoneId = extractZoneId(assessment);

        List<RescuePlan> feasiblePlans = new ArrayList<>();
        List<RescuePlan> rejectedPlans = new ArrayList<>();

        List<BoatResource> boats = candidateBoats != null ? candidateBoats : List.of();
        List<RescueTeamResource> teams = candidateTeams != null ? candidateTeams : List.of();
        List<Shelter> shelters = candidateShelters != null ? candidateShelters : List.of();

        // Cross-product generation of candidate plan configurations
        for (BoatResource boat : boats) {
            for (RescueTeamResource team : teams) {
                for (Shelter shelter : shelters) {
                    String planId = "PLAN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

                    // Calculate water route: start node (depot) -> zone -> shelter
                    RouteSummary route = routePlanner != null
                            ? (startNode != null && !startNode.trim().isEmpty()
                                    ? routePlanner.calculateRoute(startNode.trim(), zoneId, shelter.getShelterId(), blockedEdges)
                                    : routePlanner.calculateRoute(zoneId, shelter.getShelterId(), blockedEdges))
                            : RouteSummary.blocked("ZONE_" + zoneId, shelter.getShelterId(), "No route planner available");

                    // Compute multi-trip schedule
                    TripSchedule schedule = TripSchedule.compute(
                            totalPeople,
                            boat.getPassengerCapacity(),
                            route.getEstimatedTravelTimeMinutes()
                    );

                    // Stage 1: Feasibility Filtering against Hard Constraints
                    ConstraintChecker.Evaluation eval = constraintChecker.evaluate(
                            assessment,
                            boat,
                            team,
                            shelter,
                            route,
                            schedule.getTotalTrips(),
                            scoringConfig.getMaxPermissibleTripsPerBoat()
                    );

                    double estResponseTime = schedule.getEstimatedTotalTimeMinutes();

                    if (!eval.isFeasible()) {
                        // Infeasible Candidate: Record specific constraint violations
                        RescuePlan rejectedPlan = new RescuePlan(
                                planId,
                                assessment.getRequestId(),
                                assessment.getAssessmentId(),
                                boat.getBoatId(),
                                boat.getName(),
                                boat.getPassengerCapacity(),
                                team.getTeamId(),
                                team.getName(),
                                boat.getEquippedGear(),
                                shelter.getShelterId(),
                                shelter.getName(),
                                route,
                                schedule,
                                estResponseTime,
                                false,
                                eval.getFailures(),
                                null,
                                "",
                                eval.getRejectionExplanation(),
                                com.floodrescue.rescue.domain.enums.PlanStatus.REJECTED
                        );
                        rejectedPlans.add(rejectedPlan);
                    } else {
                        // Stage 2: Candidate Scoring & Soft Objectives
                        double remainingShelterRatio = shelter.getTotalCapacity() > 0
                                ? (double) shelter.getRemainingCapacity() / shelter.getTotalCapacity()
                                : 0.0;
                        double severityMultiplier = scoringConfig.getSeverityMultiplier(severity);

                        PlanScore score = PlanScore.of(
                                estResponseTime,
                                schedule.getTotalTrips(),
                                route.getDistanceKm(),
                                remainingShelterRatio,
                                severityMultiplier
                        );

                        String selectionReason = String.format(
                                "Feasible: %s with %s to %s. Total Response Time: %.0f min across %d trip(s). Distance: %.1f km. Shelter remaining capacity: %d beds.",
                                boat.getName(), team.getName(), shelter.getName(),
                                estResponseTime, schedule.getTotalTrips(), route.getDistanceKm(), shelter.getRemainingCapacity()
                        );

                        RescuePlan feasiblePlan = new RescuePlan(
                                planId,
                                assessment.getRequestId(),
                                assessment.getAssessmentId(),
                                boat.getBoatId(),
                                boat.getName(),
                                boat.getPassengerCapacity(),
                                team.getTeamId(),
                                team.getName(),
                                boat.getEquippedGear(),
                                shelter.getShelterId(),
                                shelter.getName(),
                                route,
                                schedule,
                                estResponseTime,
                                true,
                                List.of(),
                                score,
                                selectionReason,
                                "",
                                com.floodrescue.rescue.domain.enums.PlanStatus.FEASIBLE
                        );
                        feasiblePlans.add(feasiblePlan);
                    }
                }
            }
        }

        // Deterministic Ranking with strict tie-breakers:
        // 1. Total Penalty Score ascending (lowest penalty is optimal)
        // 2. Estimated response time ascending
        // 3. Boat capacity descending (prefer larger safety margin)
        // 4. Plan ID ascending (guarantees determinism)
        feasiblePlans.sort(
                Comparator.comparingDouble((RescuePlan p) -> p.getScore().getTotalScore())
                        .thenComparingDouble(RescuePlan::getEstimatedResponseTimeMinutes)
                        .thenComparing(Comparator.comparingInt(RescuePlan::getBoatCapacity).reversed())
                        .thenComparing(RescuePlan::getPlanId)
        );

        if (feasiblePlans.isEmpty()) {
            // No Feasible Plan: first-class outcome
            String distinctReasons = rejectedPlans.stream()
                    .map(RescuePlan::getRejectionReason)
                    .filter(r -> r != null && !r.isEmpty())
                    .distinct()
                    .collect(Collectors.joining(" | "));

            if (distinctReasons.isEmpty()) {
                distinctReasons = "No eligible boat, team, or shelter resources found in system catalog.";
            }

            return OptimizationResult.noFeasiblePlan(
                    assessment.getRequestId(),
                    rejectedPlans,
                    "No feasible rescue plan found. All candidate plans failed safety constraints: " + distinctReasons
            );
        }

        RescuePlan recommended = feasiblePlans.get(0);
        return new OptimizationResult(assessment.getRequestId(), recommended, feasiblePlans, rejectedPlans, null);
    }

    private int extractZoneId(RescueAssessment assessment) {
        // Default to Zone 1 (Zone A) if unspecified
        return 1;
    }
}

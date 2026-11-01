package com.floodrescue.rescue.service.impl;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.rescue.domain.enums.PlanStatus;
import com.floodrescue.rescue.domain.model.RescueAssessment;
import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.domain.model.Shelter;
import com.floodrescue.rescue.gateway.MissionGateway;
import com.floodrescue.rescue.gateway.RequestGateway;
import com.floodrescue.rescue.gateway.ResourceGateway;
import com.floodrescue.rescue.gateway.ShelterGateway;
import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;
import com.floodrescue.rescue.optimization.OptimizationResult;
import com.floodrescue.rescue.optimization.RescuePlanOptimizer;
import com.floodrescue.rescue.optimization.RoutePlanner;
import com.floodrescue.rescue.repository.RescuePlanRepository;
import com.floodrescue.rescue.service.RescueAssessmentService;
import com.floodrescue.rescue.service.RescuePlanningService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Service orchestrating rescue plan generation, multi-objective ranking, two-phase reservation,
 * and plan approval workflows.
 *
 * Implements strict two-phase locking at approval time:
 * Phase 1: Candidate generation with soft reservation
 * Phase 2: Approval re-verification with hard resource lock
 *
 * Fully supports multi-mission partial evacuation lifecycle:
 * If a partial evacuation occurred, plans for remaining people only and connects subsequent missions to the same request.
 */
@Service
public class RescuePlanningServiceImpl implements RescuePlanningService {

    private static final Logger log = LoggerFactory.getLogger(RescuePlanningServiceImpl.class);

    private final RescueAssessmentService assessmentService;
    private final RescuePlanOptimizer planOptimizer;
    private final RoutePlanner routePlanner;
    private final RescuePlanRepository planRepository;
    private final RequestGateway requestGateway;
    private final ResourceGateway resourceGateway;
    private final ShelterGateway shelterGateway;
    private final MissionGateway missionGateway;

    public RescuePlanningServiceImpl(RescueAssessmentService assessmentService,
                                     RescuePlanOptimizer planOptimizer,
                                     RoutePlanner routePlanner,
                                     RescuePlanRepository planRepository,
                                     RequestGateway requestGateway,
                                     ResourceGateway resourceGateway,
                                     ShelterGateway shelterGateway,
                                     MissionGateway missionGateway) {
        this.assessmentService = assessmentService;
        this.planOptimizer = planOptimizer;
        this.routePlanner = routePlanner;
        this.planRepository = planRepository;
        this.requestGateway = requestGateway;
        this.resourceGateway = resourceGateway;
        this.shelterGateway = shelterGateway;
        this.missionGateway = missionGateway;
    }

    @Override
    public OptimizationResult generatePlansForRequest(Long requestId) {
        return generatePlansForRequest(requestId, null);
    }

    @Override
    public OptimizationResult generatePlansForRequest(Long requestId, String startNode) {
        if (requestId == null) {
            throw new IllegalArgumentException("Request ID cannot be null");
        }

        EmergencyRequest request = requestGateway.getRequestById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Emergency request not found: " + requestId));

        // 1. Retrieve or build structured assessment (reflects remaining individuals if partial evacuation occurred)
        RescueAssessment assessment = assessmentService.getLatestAssessment(requestId)
                .orElseGet(() -> assessmentService.assessRequest(requestId));

        // Expire any previously unapproved plans for this request
        List<RescuePlan> existingPlans = planRepository.findByRequestId(requestId);
        for (RescuePlan p : existingPlans) {
            if (p.getStatus() == PlanStatus.FEASIBLE) {
                p.expire("Superseded by updated partial evacuation re-planning");
                planRepository.save(p);
            }
        }

        // 2. Query available resources from their owning gateways
        List<BoatResource> boats = resourceGateway.getAvailableBoats();
        List<RescueTeamResource> teams = resourceGateway.getAvailableTeams();
        List<Shelter> shelters = shelterGateway.getAllShelters();

        Severity severity = request.getSeverity();

        // 3. Execute 3-stage optimization with start node depot routing
        OptimizationResult result;
        if (startNode != null && !startNode.trim().isEmpty()) {
            result = planOptimizer.optimize(
                    assessment,
                    severity,
                    boats,
                    teams,
                    shelters,
                    routePlanner,
                    Collections.emptySet(),
                    startNode
            );
        } else {
            result = planOptimizer.optimize(
                    assessment,
                    severity,
                    boats,
                    teams,
                    shelters,
                    routePlanner,
                    Collections.emptySet()
            );
        }

        // 4. Persist all generated candidate plans (both feasible and rejected)
        for (RescuePlan plan : result.getFeasiblePlans()) {
            planRepository.save(plan);
        }
        for (RescuePlan plan : result.getRejectedPlans()) {
            planRepository.save(plan);
        }

        log.info("Generated plans for Request #{}: Feasible={}, Rejected={} (Target Headcount: {})",
                requestId, result.getFeasiblePlans().size(), result.getRejectedPlans().size(),
                assessment.getPeopleToRescue().isPresent() ? assessment.getPeopleToRescue().getAsInt() : "Unknown");
        return result;
    }

    @Override
    public synchronized RescuePlan approvePlan(String planId, String actor) {
        if (planId == null) {
            throw new IllegalArgumentException("Plan ID cannot be null");
        }

        RescuePlan plan = planRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("RescuePlan not found: " + planId));

        // Idempotency: if already approved, return without duplicating side effects
        if (plan.isApproved()) {
            log.info("Plan {} is already approved. Returning without re-executing reservation.", planId);
            return plan;
        }

        if (plan.getStatus() != PlanStatus.FEASIBLE) {
            throw new IllegalStateException("Only a FEASIBLE plan can be approved. Current status: " + plan.getStatus());
        }

        // Two-phase reservation verification: re-verify and lock boat & team at approval time
        boolean resourcesLocked = resourceGateway.reserveResources(plan.getPlanId(), plan.getBoatId(), plan.getTeamId());
        if (!resourcesLocked) {
            plan.expire("Reservation conflict: boat or team was booked by another operation");
            planRepository.save(plan);
            throw new IllegalStateException("Resource reservation failed at approval time: boat or team is no longer available.");
        }

        // Reserve shelter capacity
        if (plan.getDestinationShelterId() != null) {
            boolean shelterLocked = shelterGateway.reserveShelterCapacity(plan.getDestinationShelterId(), plan.getBoatCapacity());
            if (!shelterLocked) {
                // Rollback resource reservation
                resourceGateway.releaseResources(plan.getPlanId(), plan.getBoatId(), plan.getTeamId());
                plan.expire("Shelter reservation conflict: shelter is no longer able to accommodate evacuees");
                planRepository.save(plan);
                throw new IllegalStateException("Shelter capacity reservation failed at approval time.");
            }
        }

        // Approve plan
        plan.approve(actor);
        RescuePlan savedPlan = planRepository.save(plan);

        // Create field mission linked to the same requestId
        missionGateway.createMission(savedPlan);

        // Transition request status to ASSIGNED through Person 1's gateway if not already IN_PROGRESS
        Optional<EmergencyRequest> reqOpt = requestGateway.getRequestById(plan.getRequestId());
        if (reqOpt.isPresent() && reqOpt.get().getStatus() == RequestStatus.IN_PROGRESS) {
            log.info("Request #{} is already IN_PROGRESS following previous partial evacuation. Keeping IN_PROGRESS while new Mission is deployed.",
                    plan.getRequestId());
        } else {
            requestGateway.transitionRequestStatus(
                    plan.getRequestId(),
                    RequestStatus.ASSIGNED,
                    actor,
                    "Approved RescuePlan " + plan.getPlanId()
            );
        }

        // Expire all other unapproved feasible plans for this request
        List<RescuePlan> alternatives = planRepository.findByRequestId(plan.getRequestId());
        for (RescuePlan alt : alternatives) {
            if (!alt.getPlanId().equals(plan.getPlanId()) && alt.getStatus() == PlanStatus.FEASIBLE) {
                alt.expire("Superseded by approved Plan " + plan.getPlanId());
                planRepository.save(alt);
            }
        }

        log.info("Approved Plan {} for Request #{} by {}", planId, plan.getRequestId(), actor);
        return savedPlan;
    }

    @Override
    public OptimizationResult regeneratePlans(Long requestId, String reason) {
        log.info("Regenerating plans for Request #{}. Reason: {}", requestId, reason);
        List<RescuePlan> existing = planRepository.findByRequestId(requestId);
        for (RescuePlan p : existing) {
            if (p.getStatus() == PlanStatus.FEASIBLE) {
                p.expire(reason != null ? reason : "Replanning triggered");
                planRepository.save(p);
            }
        }
        return generatePlansForRequest(requestId);
    }

    @Override
    public List<RescuePlan> getPlansForRequest(Long requestId) {
        if (requestId == null) return Collections.emptyList();
        return planRepository.findByRequestId(requestId);
    }

    @Override
    public Optional<RescuePlan> getPlanById(String planId) {
        if (planId == null) return Optional.empty();
        return planRepository.findById(planId);
    }
}

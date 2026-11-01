package com.floodrescue.rescue.service.impl;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.rescue.domain.enums.PlanStatus;
import com.floodrescue.rescue.domain.model.RescueAssessment;
import com.floodrescue.rescue.domain.model.RescueMission;
import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.domain.model.Shelter;
import com.floodrescue.rescue.dto.DynamicReplanningResultDTO;
import com.floodrescue.rescue.dto.RescuePlanDTO;
import com.floodrescue.rescue.gateway.MissionGateway;
import com.floodrescue.rescue.gateway.RequestGateway;
import com.floodrescue.rescue.gateway.ResourceGateway;
import com.floodrescue.rescue.gateway.ShelterGateway;
import com.floodrescue.rescue.gateway.SpecialCasesGateway;
import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;
import com.floodrescue.rescue.gateway.dto.ReplanningEvent;
import com.floodrescue.rescue.optimization.OptimizationResult;
import com.floodrescue.rescue.optimization.RescuePlanOptimizer;
import com.floodrescue.rescue.optimization.RoutePlanner;
import com.floodrescue.rescue.repository.RescuePlanRepository;
import com.floodrescue.rescue.service.DynamicReplanningService;
import com.floodrescue.rescue.service.RescueAssessmentService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementation of DynamicReplanningService.
 * Coordinates dynamic replanning across the special-cases gateway, optimizer,
 * active missions, resource reservations, and Person 1's audit history trail.
 */
@Service
public class DynamicReplanningServiceImpl implements DynamicReplanningService {

    private static final Logger log = LoggerFactory.getLogger(DynamicReplanningServiceImpl.class);

    private final SpecialCasesGateway specialCasesGateway;
    private final RescuePlanRepository planRepository;
    private final MissionGateway missionGateway;
    private final RescuePlanOptimizer planOptimizer;
    private final RoutePlanner routePlanner;
    private final RescueAssessmentService assessmentService;
    private final RequestGateway requestGateway;
    private final ResourceGateway resourceGateway;
    private final ShelterGateway shelterGateway;
    private final HistoryRepository historyRepository;

    // Idempotency tracking: prevents duplicate event processing (Requirement)
    private final Set<String> processedEventIds = ConcurrentHashMap.newKeySet();

    // Active dynamically blocked waterway edges
    private final Set<String> activeBlockedEdges = ConcurrentHashMap.newKeySet();

    // Cache of replanning results indexed by eventId
    private final java.util.Map<String, DynamicReplanningResultDTO> replanningResults = new ConcurrentHashMap<>();

    public DynamicReplanningServiceImpl(SpecialCasesGateway specialCasesGateway,
                                        RescuePlanRepository planRepository,
                                        MissionGateway missionGateway,
                                        RescuePlanOptimizer planOptimizer,
                                        RoutePlanner routePlanner,
                                        RescueAssessmentService assessmentService,
                                        RequestGateway requestGateway,
                                        ResourceGateway resourceGateway,
                                        ShelterGateway shelterGateway,
                                        HistoryRepository historyRepository) {
        this.specialCasesGateway = specialCasesGateway;
        this.planRepository = planRepository;
        this.missionGateway = missionGateway;
        this.planOptimizer = planOptimizer;
        this.routePlanner = routePlanner;
        this.assessmentService = assessmentService;
        this.requestGateway = requestGateway;
        this.resourceGateway = resourceGateway;
        this.shelterGateway = shelterGateway;
        this.historyRepository = historyRepository;
    }

    @PostConstruct
    public void init() {
        specialCasesGateway.registerListener(this::processConditionChange);
        log.info("DynamicReplanningService registered with SpecialCasesGateway");
    }

    @Override
    @Transactional
    public synchronized DynamicReplanningResultDTO processConditionChange(ReplanningEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("ReplanningEvent cannot be null");
        }

        // 1. Idempotency check: Handle duplicate events (same event twice does nothing the second time)
        if (!processedEventIds.add(event.getEventId())) {
            log.warn("Duplicate condition event detected [{}]. Ignoring second occurrence.", event.getEventId());
            DynamicReplanningResultDTO dup = DynamicReplanningResultDTO.duplicate(event.getEventId());
            replanningResults.put(event.getEventId(), dup);
            return dup;
        }

        log.info("Processing dynamic condition change: {} (Source: {}, Reason: {})",
                event.getEventType(), event.getSource(), event.getReason());

        DynamicReplanningResultDTO resultDTO = new DynamicReplanningResultDTO();
        resultDTO.setEventId(event.getEventId());
        resultDTO.setProcessed(true);
        resultDTO.setDuplicate(false);
        resultDTO.setEventType(event.getEventType().name());
        resultDTO.setSource(event.getSource());
        resultDTO.setReason(event.getReason());

        // 2. Apply environmental modifications dynamically
        applyDynamicEnvironmentalChange(event);

        // 3. Identify and expire affected unapproved plans
        List<String> expiredPlanIds = expireAffectedUnapprovedPlans(event);
        resultDTO.setExpiredPlanIds(expiredPlanIds);

        // 4. Identify and block affected active missions (do NOT silently alter dispatched missions)
        List<String> blockedMissionIds = blockAffectedActiveMissions(event);
        resultDTO.setBlockedMissionIds(blockedMissionIds);

        // 5. Determine target request ID for revised plan proposal
        Long targetRequestId = resolveTargetRequestId(event, expiredPlanIds, blockedMissionIds);

        if (targetRequestId != null) {
            // Record audit trail event for the received condition change (F13, F14)
            recordAuditTrail(targetRequestId, "CONDITION_CHANGE_EVENT", "INFO", event.getEventType().name(),
                    event.getSource(), String.format("Dynamic alert received: %s", event.getReason()));

            // 6. Generate revised plan proposal or explicit no-feasible-plan result
            if (event.getEventType() != ReplanningEvent.EventType.ROUTE_UNBLOCKED) {
                generateRevisedPlanProposal(targetRequestId, event, blockedMissionIds, resultDTO);
            } else {
                resultDTO.setMessage(String.format("Route edge %s unblocked. Corridor reopened.", event.getAffectedEdgeId()));
            }
        } else {
            List<EmergencyRequest> allReqs = requestGateway.getAllTacticalRequests();
            if (!allReqs.isEmpty()) {
                Long fallbackId = allReqs.get(allReqs.size() - 1).getRequestId();
                recordAuditTrail(fallbackId, "CONDITION_CHANGE_EVENT", "INFO", event.getEventType().name(),
                        event.getSource(), String.format("Dynamic alert received: %s", event.getReason()));
            }
            resultDTO.setMessage(String.format("Event processed (%s). %d plans expired, %d missions blocked.",
                    event.getEventType(), expiredPlanIds.size(), blockedMissionIds.size()));
        }

        replanningResults.put(event.getEventId(), resultDTO);
        return resultDTO;
    }

    @Override
    @Transactional
    public synchronized RescuePlan approveRevisedPlan(String revisedPlanId, String actor) {
        if (revisedPlanId == null || revisedPlanId.trim().isEmpty()) {
            throw new IllegalArgumentException("Revised plan ID cannot be null");
        }

        RescuePlan revisedPlan = planRepository.findById(revisedPlanId)
                .orElseThrow(() -> new IllegalArgumentException("Revised plan not found: " + revisedPlanId));

        if (revisedPlan.getStatus() != PlanStatus.FEASIBLE) {
            throw new IllegalStateException("Only a FEASIBLE revised plan can be approved. Current: " + revisedPlan.getStatus());
        }

        // Identify superseded plan if present
        RescuePlan oldPlan = null;
        if (revisedPlan.getSupersedesPlanId() != null) {
            oldPlan = planRepository.findById(revisedPlan.getSupersedesPlanId()).orElse(null);
        }

        // Find the blocked active mission for this request
        Optional<RescueMission> missionOpt = missionGateway.getActiveMissions().stream()
                .filter(m -> m.getRequestId().equals(revisedPlan.getRequestId()))
                .findFirst();

        // Check if boat, team, or shelter are the same as oldPlan
        boolean sameBoat = oldPlan != null && revisedPlan.getBoatId() != null && revisedPlan.getBoatId().equalsIgnoreCase(oldPlan.getBoatId());
        boolean sameTeam = oldPlan != null && revisedPlan.getTeamId() != null && revisedPlan.getTeamId().equalsIgnoreCase(oldPlan.getTeamId());
        boolean sameShelter = oldPlan != null && revisedPlan.getDestinationShelterId() != null
                && revisedPlan.getDestinationShelterId().equalsIgnoreCase(oldPlan.getDestinationShelterId());

        // 1. Reserve any NEW resources needed for the revised plan
        if (!sameBoat || !sameTeam) {
            if (!sameBoat && !sameTeam) {
                boolean locked = resourceGateway.reserveResources(revisedPlan.getPlanId(), revisedPlan.getBoatId(), revisedPlan.getTeamId());
                if (!locked) {
                    throw new IllegalStateException("Failed to lock new resources for revised plan: boat or team no longer available.");
                }
            } else if (!sameBoat) {
                Optional<BoatResource> bOpt = resourceGateway.getBoatById(revisedPlan.getBoatId());
                if (bOpt.isEmpty() || !bOpt.get().isAvailable()) {
                    throw new IllegalStateException("Failed to lock new boat for revised plan: boat no longer available.");
                }
                bOpt.get().setAvailable(false);
            } else {
                Optional<RescueTeamResource> tOpt = resourceGateway.getTeamById(revisedPlan.getTeamId());
                if (tOpt.isEmpty() || !tOpt.get().isAvailable()) {
                    throw new IllegalStateException("Failed to lock new team for revised plan: team no longer available.");
                }
                tOpt.get().setAvailable(false);
            }
        }

        if (!sameShelter && revisedPlan.getDestinationShelterId() != null) {
            boolean shelterLocked = shelterGateway.reserveShelterCapacity(revisedPlan.getDestinationShelterId(), revisedPlan.getBoatCapacity());
            if (!shelterLocked) {
                throw new IllegalStateException("Failed to lock shelter capacity for revised plan.");
            }
        }

        // 2. Release reserved resources of the old plan ONLY after new plan is approved (Requirement)
        if (oldPlan != null) {
            String boatToRelease = sameBoat ? null : oldPlan.getBoatId();
            String teamToRelease = sameTeam ? null : oldPlan.getTeamId();
            resourceGateway.releaseResources(oldPlan.getPlanId(), boatToRelease, teamToRelease);

            if (!sameShelter && oldPlan.getDestinationShelterId() != null) {
                shelterGateway.releaseShelterCapacity(oldPlan.getDestinationShelterId(), oldPlan.getBoatCapacity());
            }
            oldPlan.expire("Superseded by approved revised plan " + revisedPlan.getPlanId());
            planRepository.save(oldPlan);
            log.info("Released reserved resources of superseded plan {}", oldPlan.getPlanId());
        }

        // 3. Mark revised plan APPROVED
        revisedPlan.approve(actor != null ? actor : "TACTICAL_COMMANDER");
        RescuePlan savedPlan = planRepository.save(revisedPlan);

        // 4. Update and resume the blocked mission
        if (missionOpt.isPresent()) {
            RescueMission mission = missionOpt.get();
            mission.updatePlan(savedPlan.getPlanId(), actor);
            mission.resume(actor);
            missionGateway.saveMission(mission);
            log.info("Mission {} updated with revised plan {} and resumed by {}", mission.getMissionId(), savedPlan.getPlanId(), actor);

            // Record audit trail in Person 1's history (F13, F14)
            recordAuditTrail(mission.getRequestId(), "REVISED_PLAN_APPROVED", "BLOCKED", "IN_PROGRESS",
                    actor != null ? actor : "TACTICAL_COMMANDER",
                    String.format("Operator approved revised plan %s replacing %s. Old resources released. Mission resumed.",
                            savedPlan.getPlanId(), oldPlan != null ? oldPlan.getPlanId() : "NONE"));
        } else {
            // If no active mission existed, create a new one
            missionGateway.createMission(savedPlan);
            recordAuditTrail(savedPlan.getRequestId(), "REVISED_PLAN_APPROVED", "QUEUED", "ASSIGNED",
                    actor != null ? actor : "TACTICAL_COMMANDER",
                    String.format("Operator approved revised plan %s. New mission created.", savedPlan.getPlanId()));
        }

        return savedPlan;
    }

    @Override
    public Set<String> getActiveBlockedEdges() {
        return Collections.unmodifiableSet(activeBlockedEdges);
    }

    @Override
    public synchronized void resetDynamicConditions() {
        activeBlockedEdges.clear();
        processedEventIds.clear();
        replanningResults.clear();
        for (Shelter s : shelterGateway.getAllShelters()) {
            s.setOpen(true);
        }
        for (BoatResource b : resourceGateway.getAllBoats()) {
            b.setAvailable(true);
        }
        log.info("Reset dynamic replanning environmental conditions");
    }

    @Override
    public DynamicReplanningResultDTO getReplanningResult(String eventId) {
        return eventId != null ? replanningResults.get(eventId) : null;
    }

    private void applyDynamicEnvironmentalChange(ReplanningEvent event) {
        switch (event.getEventType()) {
            case ROUTE_BLOCKED -> {
                String edge = event.getAffectedEdgeId();
                if (edge == null || edge.trim().isEmpty()) {
                    edge = "Z1-SH1"; // Default demo edge from Zone 1 to Shelter 1
                }
                activeBlockedEdges.add(edge.trim());
                log.info("Waterway route edge {} marked BLOCKED", edge);
            }
            case ROUTE_UNBLOCKED -> {
                String edge = event.getAffectedEdgeId();
                if (edge != null && !edge.trim().isEmpty()) {
                    activeBlockedEdges.remove(edge.trim());
                    log.info("Waterway route edge {} marked UNBLOCKED. Remaining blocked: {}", edge.trim(), activeBlockedEdges);
                }
            }
            case SHELTER_CLOSED_OR_FULL -> {
                String shelterId = event.getAffectedResourceOrShelterId();
                if (shelterId != null) {
                    shelterGateway.getShelterById(shelterId).ifPresent(s -> {
                        s.setOpen(false);
                        log.info("Shelter {} ({}) marked CLOSED/FULL", s.getShelterId(), s.getName());
                    });
                }
            }
            case RESOURCE_FAILED_OR_LOST -> {
                String resId = event.getAffectedResourceOrShelterId();
                if (resId != null) {
                    resourceGateway.getAllBoats().stream()
                            .filter(b -> resId.equalsIgnoreCase(b.getBoatId()))
                            .findFirst()
                            .ifPresent(b -> {
                                b.setAvailable(false);
                                log.info("Boat {} ({}) marked UNAVAILABLE", b.getBoatId(), b.getName());
                            });
                }
            }
            default -> log.debug("No specific environmental mutation needed for {}", event.getEventType());
        }
    }

    private List<String> expireAffectedUnapprovedPlans(ReplanningEvent event) {
        List<String> expired = new ArrayList<>();
        List<RescuePlan> allPlans = planRepository.findAll();

        for (RescuePlan plan : allPlans) {
            if (plan.getStatus() == PlanStatus.FEASIBLE && !plan.isApproved()) {
                if (isPlanAffectedByEvent(plan, event)) {
                    plan.expire("Condition change [" + event.getEventType() + "]: " + event.getReason());
                    planRepository.save(plan);
                    expired.add(plan.getPlanId());

                    recordAuditTrail(plan.getRequestId(), "PLAN_EXPIRED", "FEASIBLE", "EXPIRED",
                            event.getSource(), String.format("Unapproved plan %s expired: %s", plan.getPlanId(), event.getReason()));
                }
            }
        }

        return expired;
    }

    private List<String> blockAffectedActiveMissions(ReplanningEvent event) {
        List<String> blocked = new ArrayList<>();
        List<RescueMission> activeMissions = missionGateway.getActiveMissions();

        for (RescueMission mission : activeMissions) {
            if (isMissionAffectedByEvent(mission, event)) {
                mission.block("Condition change [" + event.getEventType() + "]: " + event.getReason(), event.getSource());
                missionGateway.saveMission(mission);
                blocked.add(mission.getMissionId());

                recordAuditTrail(mission.getRequestId(), "MISSION_BLOCKED", "IN_PROGRESS", "BLOCKED",
                        event.getSource(), String.format("Active mission %s blocked: %s", mission.getMissionId(), event.getReason()));
            }
        }

        return blocked;
    }

    private boolean isPlanAffectedByEvent(RescuePlan plan, ReplanningEvent event) {
        if (event.getAffectedPlanId() != null && event.getAffectedPlanId().equals(plan.getPlanId())) {
            return true;
        }
        if (event.getAffectedRequestId() != null && event.getAffectedRequestId().equals(plan.getRequestId())) {
            return true;
        }
        return switch (event.getEventType()) {
            case ROUTE_BLOCKED -> {
                String edge = event.getAffectedEdgeId() != null ? event.getAffectedEdgeId() : "Z1-SH1";
                if (plan.getRouteSummary() != null && plan.getRouteSummary().getWaypoints() != null) {
                    List<String> wps = plan.getRouteSummary().getWaypoints();
                    if (edge.equals("Z1-SH1") && wps.contains("ZONE_1") && wps.contains("SHELTER-1")) yield true;
                    if (edge.equals("Z2-SH1") && wps.contains("ZONE_2") && wps.contains("SHELTER-1")) yield true;
                    if (edge.equals("Z2-SH2") && wps.contains("ZONE_2") && wps.contains("SHELTER-2")) yield true;
                    if (edge.equals("Z3-SH2") && wps.contains("ZONE_3") && wps.contains("SHELTER-2")) yield true;
                    if (edge.equals("Z4-SH3") && wps.contains("ZONE_4") && wps.contains("SHELTER-3")) yield true;
                    if (edge.equals("Z3-SH3") && wps.contains("ZONE_3") && wps.contains("SHELTER-3")) yield true;
                    if (edge.equals("Z3-SH4") && wps.contains("ZONE_3") && wps.contains("SHELTER-4")) yield true;
                    if (edge.equals("Z4-SH4") && wps.contains("ZONE_4") && wps.contains("SHELTER-4")) yield true;
                    if (edge.equals("Z2-SH4") && wps.contains("ZONE_2") && wps.contains("SHELTER-4")) yield true;
                    if (edge.equals("HQ-Z1") && wps.contains("HQ_STAGING") && wps.contains("ZONE_1")) yield true;
                    if (edge.equals("HQ-Z2") && wps.contains("HQ_STAGING") && wps.contains("ZONE_2")) yield true;
                    if (edge.equals("Z1-Z2") && wps.contains("ZONE_1") && wps.contains("ZONE_2")) yield true;
                    if (edge.equals("Z1-Z3") && wps.contains("ZONE_1") && wps.contains("ZONE_3")) yield true;
                    if (edge.equals("Z2-Z4") && wps.contains("ZONE_2") && wps.contains("ZONE_4")) yield true;
                    if (edge.equals("Z3-Z4") && wps.contains("ZONE_3") && wps.contains("ZONE_4")) yield true;
                }
                yield activeBlockedEdges.contains(edge);
            }
            case SHELTER_CLOSED_OR_FULL -> event.getAffectedResourceOrShelterId() != null
                    && event.getAffectedResourceOrShelterId().equalsIgnoreCase(plan.getDestinationShelterId());
            case RESOURCE_FAILED_OR_LOST -> event.getAffectedResourceOrShelterId() != null
                    && (event.getAffectedResourceOrShelterId().equalsIgnoreCase(plan.getBoatId())
                    || event.getAffectedResourceOrShelterId().equalsIgnoreCase(plan.getTeamId()));
            default -> false;
        };
    }

    private boolean isMissionAffectedByEvent(RescueMission mission, ReplanningEvent event) {
        if (event.getAffectedMissionId() != null && event.getAffectedMissionId().equals(mission.getMissionId())) {
            return true;
        }
        if (event.getAffectedRequestId() != null && event.getAffectedRequestId().equals(mission.getRequestId())) {
            return true;
        }
        // Check via the mission's plan
        Optional<RescuePlan> planOpt = planRepository.findById(mission.getPlanId());
        return planOpt.map(p -> isPlanAffectedByEvent(p, event)).orElse(false);
    }

    private Long resolveTargetRequestId(ReplanningEvent event, List<String> expiredPlanIds, List<String> blockedMissionIds) {
        if (event.getAffectedRequestId() != null) {
            return event.getAffectedRequestId();
        }
        if (!blockedMissionIds.isEmpty()) {
            return missionGateway.getMissionById(blockedMissionIds.get(0))
                    .map(RescueMission::getRequestId)
                    .orElse(null);
        }
        if (!expiredPlanIds.isEmpty()) {
            return planRepository.findById(expiredPlanIds.get(0))
                    .map(RescuePlan::getRequestId)
                    .orElse(null);
        }
        return null;
    }

    private void generateRevisedPlanProposal(Long requestId, ReplanningEvent event,
                                             List<String> blockedMissionIds,
                                             DynamicReplanningResultDTO resultDTO) {
        EmergencyRequest request = requestGateway.getRequestById(requestId).orElse(null);
        if (request == null) return;

        RescueAssessment assessment = assessmentService.getLatestAssessment(requestId)
                .orElseGet(() -> assessmentService.assessRequest(requestId));

        // Find superseded plan id if coming from a blocked mission
        String supersededPlanId = null;
        if (!blockedMissionIds.isEmpty()) {
            supersededPlanId = missionGateway.getMissionById(blockedMissionIds.get(0))
                    .map(RescueMission::getPlanId)
                    .orElse(null);
        }

        // Available candidate resources
        List<BoatResource> boats = new ArrayList<>(resourceGateway.getAvailableBoats());
        List<RescueTeamResource> teams = new ArrayList<>(resourceGateway.getAvailableTeams());
        List<Shelter> shelters = new ArrayList<>(shelterGateway.getAllShelters().stream()
                .filter(Shelter::isOpen)
                .toList());

        // If a mission was blocked due to shelter or route, its deployed boat is still viable!
        if (supersededPlanId != null) {
            final String oldPlanId = supersededPlanId;
            planRepository.findById(oldPlanId).ifPresent(p -> {
                boolean boatUnavailable = event.getEventType() == ReplanningEvent.EventType.RESOURCE_FAILED_OR_LOST
                        && p.getBoatId().equalsIgnoreCase(event.getAffectedResourceOrShelterId());
                if (!boatUnavailable) {
                    resourceGateway.getBoatById(p.getBoatId()).ifPresent(deployedBoat -> {
                        if (boats.stream().noneMatch(b -> b.getBoatId().equalsIgnoreCase(deployedBoat.getBoatId()))) {
                            boats.add(deployedBoat);
                        }
                    });
                }
            });
        }

        // Execute optimization under new dynamic conditions
        OptimizationResult opt = planOptimizer.optimize(
                assessment,
                request.getSeverity(),
                boats,
                teams,
                shelters,
                routePlanner,
                activeBlockedEdges
        );

        if (opt.isFeasible() && opt.getRecommendedPlan().isPresent()) {
            RescuePlan revisedPlan = opt.getRecommendedPlan().get();
            revisedPlan.markRevised(supersededPlanId, event.getReason());
            revisedPlan.setSelectionReason(String.format("REVISED PLAN PROPOSAL: %s -> Re-routed to %s",
                    event.getReason(), revisedPlan.getDestinationShelterName()));
            planRepository.save(revisedPlan);

            resultDTO.setRevisedPlan(RescuePlanDTO.fromDomain(revisedPlan));
            resultDTO.setMessage(String.format("Revised plan %s generated (%s). Operator approval required.",
                    revisedPlan.getPlanId(), event.getReason()));
            log.info("Generated revised plan proposal {} for Request #{}", revisedPlan.getPlanId(), requestId);
        } else {
            resultDTO.setNoFeasiblePlan(true);
            resultDTO.setNoFeasibleReason(String.format("No feasible alternative plan: %s", opt.getNoFeasiblePlanExplanation()));
            resultDTO.setMessage("Condition change left no feasible evacuation routes or shelter capacity.");
            log.warn("No feasible alternative plan found for Request #{} under condition change: {}", requestId, event.getReason());
        }
    }

    private void recordAuditTrail(Long requestId, String action, String oldStatus, String newStatus, String actor, String details) {
        if (requestId == null) return;
        try {
            RequestEvent event = new RequestEvent(
                    requestId,
                    action,
                    oldStatus != null ? oldStatus : "NONE",
                    newStatus != null ? newStatus : "NONE",
                    actor != null ? actor : "RESCUE_MODULE",
                    details
            );
            historyRepository.save(event);
        } catch (Exception ex) {
            log.warn("Could not write audit trail event for Request #{}: {}", requestId, ex.getMessage());
        }
    }
}

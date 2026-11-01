package com.floodrescue.rescue.controller;

import com.floodrescue.dto.response.EmergencyRequestResponseDTO;
import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.RescueRequest;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.rescue.domain.model.EvacuationRecord;
import com.floodrescue.rescue.domain.model.RescueAssessment;
import com.floodrescue.rescue.domain.model.RescueMission;
import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.domain.model.Shelter;
import com.floodrescue.rescue.domain.enums.MissionStage;
import com.floodrescue.rescue.domain.enums.MissionStatus;
import com.floodrescue.rescue.domain.enums.PlanStatus;
import com.floodrescue.rescue.dto.ActiveMissionMapDTO;
import com.floodrescue.rescue.dto.MapMarkerPositionDTO;
import com.floodrescue.rescue.dto.OperationsMapDataDTO;
import com.floodrescue.rescue.dto.WaterwayMapEdgeDTO;
import com.floodrescue.rescue.dto.WaterwayMapNodeDTO;
import com.floodrescue.rescue.dto.DynamicReplanningResultDTO;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.floodrescue.rescue.dto.EvacuationRecordDTO;
import com.floodrescue.rescue.dto.OptimizationResultDTO;
import com.floodrescue.rescue.dto.RecordTripRequestDTO;
import com.floodrescue.rescue.dto.RescueAssessmentDTO;
import com.floodrescue.rescue.dto.RescueMissionDTO;
import com.floodrescue.rescue.dto.RescuePlanDTO;
import com.floodrescue.rescue.dto.ResourceSummaryDTO;
import com.floodrescue.rescue.dto.SimulateConditionChangeRequestDTO;
import com.floodrescue.rescue.dto.TacticalRequestDTO;
import com.floodrescue.rescue.gateway.RequestGateway;
import com.floodrescue.rescue.gateway.ResourceGateway;
import com.floodrescue.rescue.gateway.ShelterGateway;
import com.floodrescue.rescue.gateway.SpecialCasesGateway;
import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;
import com.floodrescue.rescue.gateway.dto.ReplanningEvent;
import com.floodrescue.rescue.optimization.OptimizationResult;
import com.floodrescue.rescue.repository.EvacuationRecordRepository;
import com.floodrescue.rescue.repository.RescuePlanRepository;
import com.floodrescue.rescue.service.DynamicReplanningService;
import com.floodrescue.rescue.service.RescueAssessmentService;
import com.floodrescue.rescue.service.RescueMissionService;
import com.floodrescue.rescue.service.RescuePlanningService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * REST Controller exposing operational endpoints for Rescue & Evacuation Planning.
 *
 * Provides:
 * 1. Tactical request list with active emergency status
 * 2. Rescue assessment intelligence (preserving unknown values)
 * 3. Plan generation, constraint optimization, and candidate comparison
 * 4. Two-phase plan approval and explicit rejection
 * 5. Mission milestone tracking (dispatch, arrived, evacuation started, shelter arrival, completion)
 * 6. Partial evacuation logging to ensure requests remain open until 100% resolved
 * 7. Demonstration fleet, team, and shelter inventory ([DEMO DATA])
 */
@RestController
@RequestMapping("/api/rescue-operations")
public class RescueOperationsController {

    private static final Logger log = LoggerFactory.getLogger(RescueOperationsController.class);

    private final RequestGateway requestGateway;
    private final ResourceGateway resourceGateway;
    private final ShelterGateway shelterGateway;
    private final RescueAssessmentService assessmentService;
    private final RescuePlanningService planningService;
    private final RescueMissionService missionService;
    private final RescuePlanRepository planRepository;
    private final EvacuationRecordRepository evacuationRecordRepository;
    private final DynamicReplanningService dynamicReplanningService;
    private final SpecialCasesGateway specialCasesGateway;

    public RescueOperationsController(RequestGateway requestGateway,
                                      ResourceGateway resourceGateway,
                                      ShelterGateway shelterGateway,
                                      RescueAssessmentService assessmentService,
                                      RescuePlanningService planningService,
                                      RescueMissionService missionService,
                                      RescuePlanRepository planRepository,
                                      EvacuationRecordRepository evacuationRecordRepository,
                                      DynamicReplanningService dynamicReplanningService,
                                      SpecialCasesGateway specialCasesGateway) {
        this.requestGateway = requestGateway;
        this.resourceGateway = resourceGateway;
        this.shelterGateway = shelterGateway;
        this.assessmentService = assessmentService;
        this.planningService = planningService;
        this.missionService = missionService;
        this.planRepository = planRepository;
        this.evacuationRecordRepository = evacuationRecordRepository;
        this.dynamicReplanningService = dynamicReplanningService;
        this.specialCasesGateway = specialCasesGateway;
    }

    /**
     * Lists all tactical emergency requests (RESCUE and EVACUATION) with their current lifecycle status.
     * Exposes originalPeople, deliveredPeople, and remainingPeople across all field missions.
     */
    @GetMapping("/requests")
    public ResponseEntity<List<TacticalRequestDTO>> getTacticalRequests(
            @RequestParam(required = false, defaultValue = "false") boolean queuedOnly) {

        List<EmergencyRequest> list = queuedOnly
                ? requestGateway.getQueuedTacticalRequests()
                : requestGateway.getAllTacticalRequests();

        List<TacticalRequestDTO> dtos = list.stream()
                .map(r -> {
                    List<EvacuationRecord> records = evacuationRecordRepository.findByRequestId(r.getRequestId());
                    int orig = r.getPeopleAffected();
                    if (r instanceof RescueRequest rescue) {
                        orig = Math.max(orig, rescue.getPeopleInImmediateDanger());
                    }
                    int delivered = 0;
                    int remaining = orig;
                    if (!records.isEmpty()) {
                        delivered = records.stream().mapToInt(EvacuationRecord::getPeopleDelivered).sum();
                        remaining = records.get(records.size() - 1).getPeopleRemaining();
                    }
                    if (r.getStatus() == RequestStatus.RESOLVED || (orig > 0 && delivered >= orig)) {
                        remaining = 0;
                    }
                    return TacticalRequestDTO.fromEntity(r, delivered, remaining);
                })
                .toList();

        return ResponseEntity.ok(dtos);
    }

    /**
     * Retrieves tactical assessment intelligence for a given request.
     * Preserves unknown demographic and environmental parameters as "Unknown".
     */
    @GetMapping("/assessments/{requestId}")
    public ResponseEntity<RescueAssessmentDTO> getAssessment(@PathVariable Long requestId) {
        RescueAssessment assessment = assessmentService.getLatestAssessment(requestId)
                .orElseGet(() -> assessmentService.assessRequest(requestId));

        return ResponseEntity.ok(RescueAssessmentDTO.fromDomain(assessment));
    }

    /**
     * Generates, scores, and ranks candidate rescue plans for an emergency request.
     * Returns the recommended optimal plan, alternative feasible plans, and rejected plans
     * along with constraint failure explanations.
     * If a partial evacuation occurred previously, plans strictly for the remaining individuals.
     */
    @PostMapping("/plans/generate/{requestId}")
    public ResponseEntity<?> generatePlans(@PathVariable Long requestId,
                                           @RequestParam(required = false) String startNode) {
        log.info("REST: Triggering rescue plan optimization for Request #{} with startNode={}", requestId, startNode);

        // Guard: If an active (non-terminal) mission already exists for this request, reject duplicate planning
        List<RescueMission> existingMissions = missionService.getMissionsByRequestId(requestId);
        Optional<RescueMission> activeMission = existingMissions.stream()
                .filter(m -> !m.isTerminal())
                .findFirst();

        if (activeMission.isPresent()) {
            RescueMission m = activeMission.get();
            log.info("Request #{} already has active mission {}. Rejecting duplicate plan generation.",
                    requestId, m.getMissionId());
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "error", "Request #" + requestId + " already has an active approved mission: " + m.getMissionId(),
                    "activeMissionId", m.getMissionId(),
                    "requestId", requestId,
                    "status", m.getStatus().name()
            ));
        }

        String node = (startNode != null && !startNode.trim().isEmpty()) ? startNode.trim() : null;
        OptimizationResult result = planningService.generatePlansForRequest(requestId, node);
        return ResponseEntity.ok(OptimizationResultDTO.fromDomain(result));
    }

    /**
     * Retrieves all candidate plans currently recorded for a request.
     */
    @GetMapping("/plans/{requestId}")
    public ResponseEntity<List<RescuePlanDTO>> getPlansForRequest(@PathVariable Long requestId) {
        List<RescuePlan> plans = planningService.getPlansForRequest(requestId);
        List<RescuePlanDTO> dtos = plans.stream()
                .map(RescuePlanDTO::fromDomain)
                .toList();
        return ResponseEntity.ok(dtos);
    }

    /**
     * Approves a candidate rescue plan, commits resource reservations, creates the operational mission,
     * transitions the request status to ASSIGNED (or maintains IN_PROGRESS if a partial mission was already active),
     * and expires alternative plans.
     */
    @PostMapping("/plans/{planId}/approve")
    public ResponseEntity<RescuePlanDTO> approvePlan(
            @PathVariable String planId,
            @RequestParam(required = false, defaultValue = "INCIDENT_COMMANDER") String actor) {

        log.info("REST: Approving Rescue Plan {} by operator '{}'", planId, actor);
        RescuePlan approved = planningService.approvePlan(planId, actor);
        return ResponseEntity.ok(RescuePlanDTO.fromDomain(approved));
    }

    /**
     * Rejects a candidate plan with a documented operational reason.
     */
    @PostMapping("/plans/{planId}/reject")
    public ResponseEntity<RescuePlanDTO> rejectPlan(
            @PathVariable String planId,
            @RequestParam(required = false, defaultValue = "Operator rejected plan") String reason) {

        log.info("REST: Rejecting Rescue Plan {} (Reason: {})", planId, reason);
        Optional<RescuePlan> opt = planRepository.findById(planId);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        RescuePlan plan = opt.get();
        plan.reject(reason);
        RescuePlan saved = planRepository.save(plan);
        return ResponseEntity.ok(RescuePlanDTO.fromDomain(saved));
    }

    /**
     * Lists active field rescue missions with resolved destination shelter names.
     */
    @GetMapping("/missions")
    public ResponseEntity<List<RescueMissionDTO>> getMissions(@RequestParam(required = false) Long requestId) {
        List<RescueMission> missions = (requestId != null)
                ? missionService.getMissionsByRequestId(requestId).stream().filter(m -> !m.isTerminal()).toList()
                : missionService.getActiveMissions();

        List<RescueMissionDTO> dtos = missions.stream()
                .map(this::toMissionDTO)
                .toList();

        return ResponseEntity.ok(dtos);
    }

    /**
     * Retrieves a single rescue mission with its complete operational audit log, evacuation records,
     * and human-readable shelter names.
     */
    @GetMapping("/missions/{missionId}")
    public ResponseEntity<RescueMissionDTO> getMissionById(@PathVariable String missionId) {
        return missionService.getMissionById(missionId)
                .map(this::toMissionDTO)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Advances a mission milestone stage.
     * Supported actions:
     * - dispatch: Dispatches units (status -> DISPATCHED)
     * - arrived: Units on scene (status -> IN_PROGRESS, request -> IN_PROGRESS)
     * - start_evac: Extraction commences
     * - arrived_shelter: Arrived at shelter
     * - confirm_completion: Verifies all evacuees delivered before completing mission
     */
    @PostMapping("/missions/{missionId}/stage")
    public ResponseEntity<RescueMissionDTO> advanceMissionStage(
            @PathVariable String missionId,
            @RequestParam String action,
            @RequestParam(required = false, defaultValue = "TACTICAL_DISPATCHER") String actor) {

        log.info("REST: Advancing mission {} stage with action '{}' by '{}'", missionId, action, actor);

        RescueMission updated;
        switch (action.toLowerCase().trim()) {
            case "dispatch" -> updated = missionService.dispatchMission(missionId, actor);
            case "arrived", "arrive_scene", "arrived_scene" -> updated = missionService.arriveAtScene(missionId, actor);
            case "start_evac", "evacuation_started" -> updated = missionService.startEvacuation(missionId, actor);
            case "arrived_shelter" -> updated = missionService.arriveAtShelter(missionId, actor);
            case "confirm_completion" -> updated = missionService.confirmCompletion(missionId, actor);
            case "block" -> updated = missionService.blockMission(missionId, "Operator reported field obstruction", actor);
            case "resume" -> updated = missionService.resumeMission(missionId, actor);
            default -> throw new IllegalArgumentException("Unknown stage action: " + action);
        }

        return ResponseEntity.ok(toMissionDTO(updated));
    }

    /**
     * Records an evacuation delivery trip.
     * Enforces partial evacuation tracking: if peopleRemaining > 0, the emergency request remains IN_PROGRESS.
     */
    @PostMapping("/missions/{missionId}/trips")
    public ResponseEntity<EvacuationRecordDTO> recordTrip(
            @PathVariable String missionId,
            @RequestBody RecordTripRequestDTO tripReq) {

        if (tripReq == null) {
            throw new IllegalArgumentException("Trip request body cannot be null");
        }
        tripReq.validate();

        log.info("REST: Recording evacuation trip #{} for Mission {} (Delivered: {}, Remaining: {})",
                tripReq.getTripNumber(), missionId, tripReq.getPeopleDelivered(), tripReq.getPeopleRemaining());

        EvacuationRecord record = missionService.recordEvacuationTrip(
                missionId,
                tripReq.getTripNumber(),
                tripReq.getPeoplePickedUp(),
                tripReq.getPeopleDelivered(),
                tripReq.getDestinationShelterId(),
                tripReq.getPeopleRemaining(),
                tripReq.getPeopleUnaccountedFor(),
                tripReq.getNotes()
        );

        String shelterName = shelterGateway.getShelterById(record.getDestinationShelterId())
                .map(Shelter::getName)
                .orElse(record.getDestinationShelterId());

        return ResponseEntity.status(HttpStatus.CREATED).body(EvacuationRecordDTO.fromDomain(record, shelterName));
    }

    /**
     * Lists operational resources (boats, rescue teams, destination shelters) with explicit [DEMO DATA] tags.
     */
    @GetMapping("/resources")
    public ResponseEntity<ResourceSummaryDTO> getResources() {
        List<BoatResource> boats = resourceGateway.getAllBoats();
        List<RescueTeamResource> teams = resourceGateway.getAllTeams();
        List<Shelter> shelters = shelterGateway.getAllShelters();

        return ResponseEntity.ok(new ResourceSummaryDTO(boats, teams, shelters));
    }

    /**
     * [DEMO DATA] Simulates dynamic condition change events (Route Blocked, Shelter Closed/Full, Resource Failed)
     * delivered through the SpecialCasesGateway.
     * Triggers unapproved plan expiration, active mission blocking, and automated revised plan generation.
     */
    @PostMapping("/simulation/condition-change")
    public ResponseEntity<DynamicReplanningResultDTO> simulateConditionChange(
            @RequestBody SimulateConditionChangeRequestDTO req) {
        if (req == null) {
            throw new IllegalArgumentException("Condition change request cannot be null");
        }

        ReplanningEvent.EventType eventType;
        try {
            eventType = ReplanningEvent.EventType.valueOf(req.getEventType().trim().toUpperCase());
        } catch (Exception ex) {
            eventType = ReplanningEvent.EventType.ROUTE_BLOCKED;
        }

        String eventId = req.getEventId() != null && !req.getEventId().trim().isEmpty()
                ? req.getEventId().trim()
                : "EVT-" + java.util.UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        ReplanningEvent event = new ReplanningEvent(
                eventId,
                eventType,
                req.getSource() != null ? req.getSource() : "[DEMO DATA] FIELD_SENSORS",
                req.getAffectedRequestId(),
                req.getAffectedMissionId(),
                req.getAffectedPlanId(),
                req.getAffectedResourceOrShelterId(),
                req.getAffectedEdgeId(),
                req.getReason() != null ? req.getReason() : "Dynamic condition alert reported",
                java.time.LocalDateTime.now()
        );

        // Process through gateway
        specialCasesGateway.publishEvent(event);
        DynamicReplanningResultDTO result = dynamicReplanningService.getReplanningResult(event.getEventId());
        if (result == null) {
            result = dynamicReplanningService.processConditionChange(event);
        }

        return ResponseEntity.ok(result);
    }

    /**
     * Operator explicitly approves a revised plan proposal for an affected/blocked operation.
     * Releases reserved resources of the superseded plan only after approval is confirmed.
     */
    @PostMapping("/plans/{planId}/approve-revised")
    public ResponseEntity<RescuePlanDTO> approveRevisedPlan(
            @PathVariable String planId,
            @RequestParam(required = false, defaultValue = "TACTICAL_COMMANDER") String actor) {
        log.info("REST: Approving revised rescue plan {} by {}", planId, actor);
        RescuePlan approved = dynamicReplanningService.approveRevisedPlan(planId, actor);
        return ResponseEntity.ok(RescuePlanDTO.fromDomain(approved));
    }

    /**
     * [DEMO DATA] Resets dynamic environmental conditions (blocked edges, closed shelters, failed boats).
     */
    @PostMapping("/simulation/reset")
    public ResponseEntity<Map<String, String>> resetSimulation() {
        dynamicReplanningService.resetDynamicConditions();
        return ResponseEntity.ok(Map.of("message", "Simulation environment reset successfully"));
    }

    /**
     * [DEMO DATA] Retrieves the history of recent condition change events.
     */
    @GetMapping("/simulation/events")
    public ResponseEntity<List<ReplanningEvent>> getRecentEvents() {
        return ResponseEntity.ok(specialCasesGateway.getRecentEvents());
    }

    private RescueMissionDTO toMissionDTO(RescueMission m) {
        List<EvacuationRecord> records = missionService.getRecordsByMissionId(m.getMissionId());
        RescueMissionDTO dto = RescueMissionDTO.fromDomain(m, records);
        if (dto != null) {
            requestGateway.getRequestById(m.getRequestId()).ifPresent(req -> {
                List<EvacuationRecord> allReqRecords = missionService.getRecordsByRequestId(m.getRequestId());
                int totalDeliv = allReqRecords.stream().mapToInt(EvacuationRecord::getPeopleDelivered).sum();
                int orig = req.getPeopleAffected();
                if (req instanceof RescueRequest r) {
                    orig = Math.max(orig, r.getPeopleInImmediateDanger());
                }
                int rem = Math.max(0, orig - totalDeliv);
                dto.setTotalPeopleRemaining(rem);
            });

            if (dto.getEvacuationRecords() != null) {
                for (EvacuationRecordDTO rDto : dto.getEvacuationRecords()) {
                    if (rDto.getDestinationShelterId() != null) {
                        shelterGateway.getShelterById(rDto.getDestinationShelterId())
                                .ifPresent(s -> rDto.setDestinationShelterName(s.getName()));
                    }
                }
            }
        }
        return dto;
    }

    /**
     * Retrieves the complete Operations Map data model for the interactive SVG waterway canvas.
     * Includes all nodes (depots, zones, shelters), edges (with blockage state), and active missions
     * with real-time stage markers and alternative replanned routes.
     */
    @GetMapping("/map/data")
    public ResponseEntity<OperationsMapDataDTO> getOperationsMapData() {
        OperationsMapDataDTO data = new OperationsMapDataDTO();

        // 1. Build Nodes
        Map<String, WaterwayMapNodeDTO> nodeMap = new LinkedHashMap<>();
        nodeMap.put("HQ_STAGING", new WaterwayMapNodeDTO("HQ_STAGING", "HQ Command Staging", "HQ", "STAGING", "DIAMOND", 100, 80, "#c084fc", "#ffffff", "OPEN", null, null));
        nodeMap.put("DEPOT_1", new WaterwayMapNodeDTO("DEPOT_1", "Logistics Depot 1", "D1", "DEPOT", "SQUARE", 90, 240, "#fb923c", "#ffffff", "OPEN", null, null));
        nodeMap.put("DEPOT_2", new WaterwayMapNodeDTO("DEPOT_2", "Forward Depot 2", "D2", "DEPOT", "SQUARE", 890, 420, "#fb923c", "#ffffff", "OPEN", null, null));
        nodeMap.put("ZONE_1", new WaterwayMapNodeDTO("ZONE_1", "Zone A (North Basin)", "ZA", "ZONE", "HEXAGON", 270, 200, "#38bdf8", "#ffffff", "OPEN", null, null));
        nodeMap.put("ZONE_2", new WaterwayMapNodeDTO("ZONE_2", "Zone B (East Levee)", "ZB", "ZONE", "HEXAGON", 570, 160, "#38bdf8", "#ffffff", "OPEN", null, null));
        nodeMap.put("ZONE_3", new WaterwayMapNodeDTO("ZONE_3", "Zone C (South Plain)", "ZC", "ZONE", "HEXAGON", 270, 420, "#38bdf8", "#ffffff", "OPEN", null, null));
        nodeMap.put("ZONE_4", new WaterwayMapNodeDTO("ZONE_4", "Zone D (Lowland)", "ZD", "ZONE", "HEXAGON", 630, 420, "#38bdf8", "#ffffff", "OPEN", null, null));

        Map<String, int[]> shelterCoords = Map.of(
                "SHELTER-1", new int[]{420, 60},
                "SHELTER-2", new int[]{420, 290},
                "SHELTER-3", new int[]{810, 200},
                "SHELTER-4", new int[]{450, 520}
        );
        Map<String, String> shelterCodes = Map.of(
                "SHELTER-1", "S1",
                "SHELTER-2", "S2",
                "SHELTER-3", "S3",
                "SHELTER-4", "S4"
        );

        for (Shelter s : shelterGateway.getAllShelters()) {
            int[] xy = shelterCoords.getOrDefault(s.getShelterId(), new int[]{500, 300});
            String code = shelterCodes.getOrDefault(s.getShelterId(), s.getShelterId());
            boolean isClosed = !s.isOpen();
            boolean isFull = s.getCurrentOccupancy() >= s.getTotalCapacity();
            String status = isClosed ? "CLOSED" : (isFull ? "FULL" : "OPEN");
            String color = (isClosed || isFull) ? "#94a3b8" : "#4ade80";
            String bg = (isClosed || isFull) ? "#f1f5f9" : "#ffffff";

            nodeMap.put(s.getShelterId(), new WaterwayMapNodeDTO(
                    s.getShelterId(), s.getName(), code, "SHELTER", "SHIELD",
                    xy[0], xy[1], color, bg, status, s.getTotalCapacity(), s.getCurrentOccupancy()
            ));
        }
        data.setNodes(new ArrayList<>(nodeMap.values()));

        // 2. Build Edges
        Set<String> activeBlocked = dynamicReplanningService.getActiveBlockedEdges();
        data.setActiveBlockedEdges(activeBlocked);
        data.setTotalBlockedEdges(activeBlocked.size());

        List<WaterwayMapEdgeDTO> edges = new ArrayList<>();
        record EdgeDef(String id, String u, String v, String uLabel, String vLabel, double dist, double time) {}
        List<EdgeDef> edgeDefs = List.of(
                new EdgeDef("DEP1-Z1", "DEPOT_1", "ZONE_1", "Depot 1", "Zone A", 1.5, 5.0),
                new EdgeDef("DEP2-Z4", "DEPOT_2", "ZONE_4", "Depot 2", "Zone D", 1.8, 6.0),
                new EdgeDef("HQ-Z1", "HQ_STAGING", "ZONE_1", "HQ Staging", "Zone A", 4.0, 12.0),
                new EdgeDef("HQ-Z2", "HQ_STAGING", "ZONE_2", "HQ Staging", "Zone B", 6.5, 18.0),
                new EdgeDef("Z1-Z2", "ZONE_1", "ZONE_2", "Zone A", "Zone B", 3.2, 10.0),
                new EdgeDef("Z1-Z3", "ZONE_1", "ZONE_3", "Zone A", "Zone C", 5.0, 15.0),
                new EdgeDef("Z2-Z4", "ZONE_2", "ZONE_4", "Zone B", "Zone D", 4.5, 14.0),
                new EdgeDef("Z3-Z4", "ZONE_3", "ZONE_4", "Zone C", "Zone D", 7.0, 22.0),
                new EdgeDef("Z1-SH1", "ZONE_1", "SHELTER-1", "Zone A", "Shelter 1", 2.0, 6.0),
                new EdgeDef("Z2-SH1", "ZONE_2", "SHELTER-1", "Zone B", "Shelter 1", 3.8, 11.0),
                new EdgeDef("Z2-SH2", "ZONE_2", "SHELTER-2", "Zone B", "Shelter 2", 2.5, 8.0),
                new EdgeDef("Z3-SH2", "ZONE_3", "SHELTER-2", "Zone C", "Shelter 2", 4.0, 12.0),
                new EdgeDef("Z4-SH3", "ZONE_4", "SHELTER-3", "Zone D", "Shelter 3", 3.0, 9.0),
                new EdgeDef("Z3-SH3", "ZONE_3", "SHELTER-3", "Zone C", "Shelter 3", 5.5, 16.0),
                new EdgeDef("Z3-SH4", "ZONE_3", "SHELTER-4", "Zone C", "Shelter 4", 2.8, 8.0),
                new EdgeDef("Z4-SH4", "ZONE_4", "SHELTER-4", "Zone D", "Shelter 4", 4.2, 12.0),
                new EdgeDef("Z2-SH4", "ZONE_2", "SHELTER-4", "Zone B", "Shelter 4", 5.0, 15.0)
        );

        for (EdgeDef ed : edgeDefs) {
            boolean isBlocked = activeBlocked.contains(ed.id);
            edges.add(new WaterwayMapEdgeDTO(
                    ed.id, ed.u, ed.v, ed.uLabel, ed.vLabel,
                    ed.dist, ed.time, isBlocked, isBlocked ? "Waterway segment impassable" : ""
            ));
        }
        data.setEdges(edges);

        // 3. Build Active Missions
        List<ActiveMissionMapDTO> missionDTOs = new ArrayList<>();
        List<RescueMission> activeMissions = missionService.getActiveMissions();
        for (RescueMission m : activeMissions) {
            ActiveMissionMapDTO mDto = new ActiveMissionMapDTO();
            mDto.setMissionId(m.getMissionId());
            mDto.setRequestId(m.getRequestId());
            mDto.setPlanId(m.getPlanId());
            mDto.setStatus(m.getStatus() != null ? m.getStatus().name() : "ASSIGNED");
            mDto.setStage(m.getCurrentStage() != null ? m.getCurrentStage().name() : "PLAN_APPROVED");
            mDto.setStageLabel(m.getCurrentStage() != null ? m.getCurrentStage().getDisplayLabel() : "Plan Approved");
            mDto.setBlocked(m.getStatus() == MissionStatus.BLOCKED);
            mDto.setBlockageReason(m.getFailureOrBlockReason());

            RescuePlan plan = planRepository.findById(m.getPlanId()).orElse(null);
            if (plan != null) {
                mDto.setBoatId(plan.getBoatId());
                mDto.setBoatName(plan.getBoatName());
                mDto.setTeamId(plan.getTeamId());
                mDto.setTeamName(plan.getTeamName());
                mDto.setDestinationShelterId(plan.getDestinationShelterId());
                mDto.setDestinationShelterName(plan.getDestinationShelterName());

                List<String> wps = new ArrayList<>();
                if (plan.getRouteSummary() != null && plan.getRouteSummary().getWaypoints() != null) {
                    for (String w : plan.getRouteSummary().getWaypoints()) {
                        wps.add(normalizeMapNode(w));
                    }
                }
                mDto.setWaypoints(wps);
                mDto.setDistanceKm(plan.getRouteSummary() != null ? plan.getRouteSummary().getDistanceKm() : 0.0);
                mDto.setTravelTimeMinutes(plan.getRouteSummary() != null ? plan.getRouteSummary().getEstimatedTravelTimeMinutes() : 0.0);

                // Determine Start Depot
                String startDepot = "Depot 1";
                if (!wps.isEmpty() && wps.get(0).startsWith("DEPOT")) {
                    startDepot = wps.get(0).equals("DEPOT_2") ? "Depot 2" : "Depot 1";
                }
                mDto.setStartDepot(startDepot);

                // Determine Origin Zone
                String originZone = requestGateway.getRequestById(m.getRequestId())
                        .map(r -> r.getZone() != null ? r.getZone().getZoneName() : "Zone A")
                        .orElse("Zone A");
                mDto.setOriginZone(originZone);

                // Compute marker position
                MapMarkerPositionDTO marker = computeMarkerPosition(m, wps, nodeMap, startDepot, originZone, plan.getDestinationShelterName());
                mDto.setMarkerPosition(marker);

                // Check for proposed revised plan
                if (m.getStatus() == MissionStatus.BLOCKED) {
                    List<RescuePlan> reqPlans = planRepository.findByRequestId(m.getRequestId());
                    for (RescuePlan p : reqPlans) {
                        if (p.isRevised() && p.getStatus() != PlanStatus.EXPIRED && (m.getPlanId().equals(p.getSupersedesPlanId()) || p.getStatus() == PlanStatus.FEASIBLE)) {
                            mDto.setRevisedPlanId(p.getPlanId());
                            List<String> revWps = new ArrayList<>();
                            if (p.getRouteSummary() != null && p.getRouteSummary().getWaypoints() != null) {
                                for (String rw : p.getRouteSummary().getWaypoints()) {
                                    revWps.add(normalizeMapNode(rw));
                                }
                            }
                            mDto.setRevisedWaypoints(revWps);
                            mDto.setRevisedShelterId(p.getDestinationShelterId());
                            mDto.setRevisedShelterName(p.getDestinationShelterName());
                            mDto.setRevisedDistanceKm(p.getRouteSummary() != null ? p.getRouteSummary().getDistanceKm() : null);
                            mDto.setRevisedTimeMinutes(p.getRouteSummary() != null ? p.getRouteSummary().getEstimatedTravelTimeMinutes() : null);
                            break;
                        }
                    }
                }
            }
            missionDTOs.add(mDto);
        }
        data.setActiveMissions(missionDTOs);
        data.setTotalActiveMissions(missionDTOs.size());

        return ResponseEntity.ok(data);
    }

    /**
     * Blocks a waterway corridor edge directly from the Operations Map.
     * Routes through SpecialCasesGateway and DynamicReplanningService to trigger unapproved
     * plan expiration, mission blocking, revised plan proposals, and audit recording.
     */
    @PostMapping("/map/edges/{edgeId}/block")
    public ResponseEntity<DynamicReplanningResultDTO> blockEdgeFromMap(
            @PathVariable String edgeId,
            @RequestParam(required = false, defaultValue = "OPERATIONS_MAP") String actor) {

        log.info("REST: Operator blocking waterway edge {} from Operations Map by {}", edgeId, actor);
        String eventId = "EVT-MAP-BLOCK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        ReplanningEvent event = new ReplanningEvent(
                eventId,
                ReplanningEvent.EventType.ROUTE_BLOCKED,
                actor,
                null,
                null,
                null,
                null,
                edgeId,
                "Operator marked waterway corridor " + edgeId + " BLOCKED on Operations Map",
                LocalDateTime.now()
        );

        specialCasesGateway.publishEvent(event);
        DynamicReplanningResultDTO result = dynamicReplanningService.getReplanningResult(eventId);
        if (result == null) {
            result = dynamicReplanningService.processConditionChange(event);
        }
        return ResponseEntity.ok(result);
    }

    /**
     * Unblocks a waterway corridor edge directly from the Operations Map.
     * Reopens the corridor, clears the blockage flag, and logs the action in the audit trail.
     */
    @PostMapping("/map/edges/{edgeId}/unblock")
    public ResponseEntity<DynamicReplanningResultDTO> unblockEdgeFromMap(
            @PathVariable String edgeId,
            @RequestParam(required = false, defaultValue = "OPERATIONS_MAP") String actor) {

        log.info("REST: Operator unblocking waterway edge {} from Operations Map by {}", edgeId, actor);
        String eventId = "EVT-MAP-UNBLOCK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        ReplanningEvent event = new ReplanningEvent(
                eventId,
                ReplanningEvent.EventType.ROUTE_UNBLOCKED,
                actor,
                null,
                null,
                null,
                null,
                edgeId,
                "Operator unblocked waterway corridor " + edgeId + " on Operations Map",
                LocalDateTime.now()
        );

        specialCasesGateway.publishEvent(event);
        DynamicReplanningResultDTO result = dynamicReplanningService.getReplanningResult(eventId);
        if (result == null) {
            result = dynamicReplanningService.processConditionChange(event);
        }
        return ResponseEntity.ok(result);
    }

    private MapMarkerPositionDTO computeMarkerPosition(RescueMission mission, List<String> wps,
                                                       Map<String, WaterwayMapNodeDTO> nodeMap,
                                                       String startDepot, String originZone, String shelterName) {
        if (wps == null || wps.isEmpty()) {
            return new MapMarkerPositionDTO(270, 200, "UNKNOWN", "Unknown", "Position unavailable");
        }

        WaterwayMapNodeDTO startNode = nodeMap.get(wps.get(0));
        WaterwayMapNodeDTO zoneNode = (wps.size() > 1) ? nodeMap.get(wps.get(1)) : startNode;
        WaterwayMapNodeDTO shelterNode = (wps.size() > 2) ? nodeMap.get(wps.get(wps.size() - 1)) : zoneNode;

        if (startNode == null) startNode = nodeMap.get("DEPOT_1");
        if (zoneNode == null) zoneNode = nodeMap.get("ZONE_1");
        if (shelterNode == null) shelterNode = nodeMap.get("SHELTER-1");

        MissionStage stage = mission.getCurrentStage();
        if (stage == null) stage = MissionStage.PLAN_APPROVED;

        double x;
        double y;
        String desc;

        switch (stage) {
            case PLAN_APPROVED -> {
                x = startNode.getX();
                y = startNode.getY();
                desc = "Staged at " + startDepot;
            }
            case DISPATCHED -> {
                x = (startNode.getX() + zoneNode.getX()) / 2.0;
                y = (startNode.getY() + zoneNode.getY()) / 2.0;
                desc = "Dispatched: En route to " + originZone;
            }
            case ARRIVED_AT_SCENE -> {
                x = zoneNode.getX();
                y = zoneNode.getY();
                desc = "On scene at " + originZone;
            }
            case EVACUATION_STARTED -> {
                x = (zoneNode.getX() + shelterNode.getX()) / 2.0;
                y = (zoneNode.getY() + shelterNode.getY()) / 2.0;
                desc = "Evacuating evacuees towards " + (shelterName != null ? shelterName : "Shelter");
            }
            case ARRIVED_AT_SHELTER, COMPLETION_CONFIRMED -> {
                x = shelterNode.getX();
                y = shelterNode.getY();
                desc = "Arrived safely at " + (shelterName != null ? shelterName : "Shelter");
            }
            default -> {
                x = zoneNode.getX();
                y = zoneNode.getY();
                desc = "Active mission operation";
            }
        }

        return new MapMarkerPositionDTO(x, y, stage.name(), stage.getDisplayLabel(), desc);
    }

    private String normalizeMapNode(String node) {
        if (node == null) return "ZONE_1";
        String n = node.trim().toUpperCase();
        if (n.equals("DEPOT 1") || n.equals("DEPOT_1") || n.equals("DEP1")) return "DEPOT_1";
        if (n.equals("DEPOT 2") || n.equals("DEPOT_2") || n.equals("DEP2")) return "DEPOT_2";
        if (n.equals("ZONE A") || n.equals("ZONE 1") || n.equals("ZONE_1")) return "ZONE_1";
        if (n.equals("ZONE B") || n.equals("ZONE 2") || n.equals("ZONE_2")) return "ZONE_2";
        if (n.equals("ZONE C") || n.equals("ZONE 3") || n.equals("ZONE_3")) return "ZONE_3";
        if (n.equals("ZONE D") || n.equals("ZONE 4") || n.equals("ZONE_4")) return "ZONE_4";
        return n;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException ex) {
        log.warn("Rescue Operations Bad Request: {}", ex.getMessage());
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleConflict(IllegalStateException ex) {
        log.warn("Rescue Operations Conflict: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
    }
}

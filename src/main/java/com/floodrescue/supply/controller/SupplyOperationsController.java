package com.floodrescue.supply.controller;

import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.DeliveryStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.dto.ActiveSupplyMissionMapDTO;
import com.floodrescue.supply.dto.AddStockRequestDTO;
import com.floodrescue.supply.dto.AssignVehicleRequestDTO;
import com.floodrescue.supply.dto.CancelMissionRequestDTO;
import com.floodrescue.supply.dto.CargoSuitabilityResultDTO;
import com.floodrescue.supply.dto.CreateDeliveryPlanRequestDTO;
import com.floodrescue.supply.dto.CreateDepotRequestDTO;
import com.floodrescue.supply.dto.DeliveryMissionResponseDTO;
import com.floodrescue.supply.dto.DeliveryPlanResponseDTO;
import com.floodrescue.supply.dto.DeliveryRecordResponseDTO;
import com.floodrescue.supply.dto.DeliveryStopResponseDTO;
import com.floodrescue.supply.dto.DeliveryVehicleResponseDTO;
import com.floodrescue.supply.dto.DepotInventoryResponseDTO;
import com.floodrescue.supply.dto.DepotResponseDTO;
import com.floodrescue.supply.dto.DispatchMissionRequestDTO;
import com.floodrescue.supply.dto.EligibleSupplyRequestDTO;
import com.floodrescue.supply.dto.MultiDepotSourcingResultDTO;
import com.floodrescue.supply.dto.OptimizedRouteDTO;
import com.floodrescue.supply.dto.PlanApprovalRequestDTO;
import com.floodrescue.supply.dto.PlanRejectionRequestDTO;
import com.floodrescue.supply.dto.PlanValidationResultDTO;
import com.floodrescue.supply.dto.RecordDeliveryRequestDTO;
import com.floodrescue.supply.dto.RegisterVehicleRequestDTO;
import com.floodrescue.supply.dto.RejectAndCreatePlanRequestDTO;
import com.floodrescue.supply.dto.DeliveryAuditLogResponseDTO;
import com.floodrescue.supply.dto.RoadBlockRequestDTO;
import com.floodrescue.supply.dto.RoadNetworkDTO;
import com.floodrescue.supply.dto.StartMissionRequestDTO;
import com.floodrescue.supply.dto.StopActionRequestDTO;
import com.floodrescue.supply.dto.UpdateVehicleRequestDTO;
import com.floodrescue.supply.service.CargoSuitabilityService;
import com.floodrescue.supply.service.DeliveryExecutionService;
import com.floodrescue.supply.service.DeliveryFleetService;
import com.floodrescue.supply.service.DeliveryPlanningService;
import com.floodrescue.supply.service.DepotInventoryService;
import com.floodrescue.supply.service.MultiDepotSourcingService;
import com.floodrescue.supply.service.RoadNetworkService;
import com.floodrescue.supply.service.SupplyRequestIntakeService;
import com.floodrescue.supply.service.VehicleAssignmentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST Controller for Person 3: Relief Supply & Multi-Zone Delivery operations.
 * Exposes endpoints for eligible request intake, stock availability preview,
 * multi-zone delivery planning, validation, plan approval, fleet management,
 * simulated land road routing, and vehicle assignment.
 */
@RestController
@RequestMapping("/api/supply-operations")
public class SupplyOperationsController {

    private static final Logger log = LoggerFactory.getLogger(SupplyOperationsController.class);

    private final SupplyRequestIntakeService supplyRequestIntakeService;
    private final DeliveryPlanningService deliveryPlanningService;
    private final MultiDepotSourcingService multiDepotSourcingService;
    private final DeliveryFleetService deliveryFleetService;
    private final CargoSuitabilityService cargoSuitabilityService;
    private final RoadNetworkService roadNetworkService;
    private final VehicleAssignmentService vehicleAssignmentService;
    private final DeliveryExecutionService deliveryExecutionService;
    private final DepotInventoryService depotInventoryService;
    private final ZoneRepository zoneRepository;

    public SupplyOperationsController(SupplyRequestIntakeService supplyRequestIntakeService,
                                      DeliveryPlanningService deliveryPlanningService,
                                      MultiDepotSourcingService multiDepotSourcingService,
                                      DeliveryFleetService deliveryFleetService,
                                      CargoSuitabilityService cargoSuitabilityService,
                                      RoadNetworkService roadNetworkService,
                                      VehicleAssignmentService vehicleAssignmentService,
                                      DeliveryExecutionService deliveryExecutionService,
                                      DepotInventoryService depotInventoryService,
                                      ZoneRepository zoneRepository) {
        this.supplyRequestIntakeService = supplyRequestIntakeService;
        this.deliveryPlanningService = deliveryPlanningService;
        this.multiDepotSourcingService = multiDepotSourcingService;
        this.deliveryFleetService = deliveryFleetService;
        this.cargoSuitabilityService = cargoSuitabilityService;
        this.roadNetworkService = roadNetworkService;
        this.vehicleAssignmentService = vehicleAssignmentService;
        this.deliveryExecutionService = deliveryExecutionService;
        this.depotInventoryService = depotInventoryService;
        this.zoneRepository = zoneRepository;
    }

    // =========================================================================
    // DEPOT & INVENTORY MANAGEMENT ENDPOINTS (PHASE 8)
    // =========================================================================

    /**
     * Create / register a new relief supply depot associated with a canonical Zone.
     */
    @PostMapping("/depots")
    public ResponseEntity<DepotResponseDTO> createDepot(@RequestBody CreateDepotRequestDTO request) {
        if (request == null) {
            throw new IllegalArgumentException("Create depot request body cannot be null");
        }
        log.info("API request to create relief depot '{}' in zone ID {}",
                request.getDepotName(), request.getZoneId());

        DepotResponseDTO created = depotInventoryService.createDepot(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * View all active relief supply depots with their inventory stock breakdown.
     */
    @GetMapping("/depots")
    public ResponseEntity<List<DepotResponseDTO>> getAllDepots() {
        List<Depot> activeDepots = depotInventoryService.getActiveDepots();
        List<DepotResponseDTO> response = activeDepots.stream()
                .map(depot -> {
                    List<DepotInventoryResponseDTO> invDTOs = depotInventoryService
                            .getInventoryByDepotId(depot.getDepotId())
                            .stream()
                            .map(inv -> DepotInventoryResponseDTO.fromEntity(inv, depot.getDepotId(), depot.getDepotName()))
                            .toList();
                    return DepotResponseDTO.fromEntity(depot, invDTOs);
                })
                .toList();
        return ResponseEntity.ok(response);
    }

    /**
     * View an individual relief supply depot by ID with its inventory breakdown.
     */
    @GetMapping("/depots/{depotId}")
    public ResponseEntity<DepotResponseDTO> getDepotById(@PathVariable Long depotId) {
        if (depotId == null || depotId <= 0) {
            throw new IllegalArgumentException("Depot ID must be a positive number");
        }
        return depotInventoryService.getDepotById(depotId)
                .map(depot -> {
                    List<DepotInventoryResponseDTO> invDTOs = depotInventoryService
                            .getInventoryByDepotId(depot.getDepotId())
                            .stream()
                            .map(inv -> DepotInventoryResponseDTO.fromEntity(inv, depot.getDepotId(), depot.getDepotName()))
                            .toList();
                    return ResponseEntity.ok(DepotResponseDTO.fromEntity(depot, invDTOs));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * View inventory balances for a specific depot.
     */
    @GetMapping("/depots/{depotId}/inventory")
    public ResponseEntity<List<DepotInventoryResponseDTO>> getDepotInventory(@PathVariable Long depotId) {
        if (depotId == null || depotId <= 0) {
            throw new IllegalArgumentException("Depot ID must be a positive number");
        }
        Depot depot = depotInventoryService.getDepotById(depotId)
                .orElseThrow(() -> new IllegalArgumentException("Depot not found with ID: " + depotId));

        List<DepotInventoryResponseDTO> response = depotInventoryService
                .getInventoryByDepotId(depotId)
                .stream()
                .map(inv -> DepotInventoryResponseDTO.fromEntity(inv, depot.getDepotId(), depot.getDepotName()))
                .toList();
        return ResponseEntity.ok(response);
    }

    /**
     * Add relief supply stock to a designated depot.
     */
    @PostMapping("/depots/{depotId}/stock")
    public ResponseEntity<DepotInventoryResponseDTO> addStock(
            @PathVariable Long depotId,
            @RequestBody AddStockRequestDTO request) {

        if (depotId == null || depotId <= 0) {
            throw new IllegalArgumentException("Depot ID must be a positive number");
        }
        if (request == null) {
            throw new IllegalArgumentException("Request body cannot be null");
        }
        if (request.getSupplyItemType() == null) {
            throw new IllegalArgumentException("Supply item type must be specified");
        }
        if (request.getQuantity() == null || Double.isNaN(request.getQuantity()) || Double.isInfinite(request.getQuantity()) || request.getQuantity() <= 0.0) {
            throw new IllegalArgumentException("Quantity must be a positive, finite number");
        }

        Depot depot = depotInventoryService.getDepotById(depotId)
                .orElseThrow(() -> new IllegalArgumentException("Depot not found with ID: " + depotId));

        DepotInventory updated = depotInventoryService.addStock(
                depotId,
                request.getSupplyItemType(),
                request.getQuantity(),
                request.getUnit()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(DepotInventoryResponseDTO.fromEntity(updated, depot.getDepotId(), depot.getDepotName()));
    }

    /**
     * View eligible supply requests awaiting relief distribution, with optional filtering.
     */
    @GetMapping("/requests/eligible")
    public ResponseEntity<List<EligibleSupplyRequestDTO>> getEligibleRequests(
            @RequestParam(required = false) Integer zoneId,
            @RequestParam(required = false) SupplyItemType supplyType,
            @RequestParam(required = false) Severity severity) {

        List<EligibleSupplyRequestDTO> requests = supplyRequestIntakeService.getEligibleSupplyRequests(zoneId, supplyType, severity);
        return ResponseEntity.ok(requests);
    }

    /**
     * View a single eligible supply request by canonical ID.
     */
    @GetMapping("/requests/eligible/{requestId}")
    public ResponseEntity<EligibleSupplyRequestDTO> getEligibleRequestById(@PathVariable Long requestId) {
        return supplyRequestIntakeService.getEligibleRequestById(requestId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Preview multi-depot stock availability for a specific eligible request.
     */
    @GetMapping("/requests/{requestId}/stock-preview")
    public ResponseEntity<MultiDepotSourcingResultDTO> previewStockForRequest(@PathVariable Long requestId) {
        return supplyRequestIntakeService.getEligibleRequestById(requestId)
                .map(req -> {
                    Zone destZone = null;
                    if (req.getZoneId() != null) {
                        destZone = zoneRepository.findById(req.getZoneId()).orElse(null);
                    }
                    MultiDepotSourcingResultDTO preview = (destZone != null)
                            ? multiDepotSourcingService.previewSourcing(req.getSupplyItemType(), req.getRemainingDemand(), destZone)
                            : multiDepotSourcingService.previewSourcing(req.getSupplyItemType(), req.getRemainingDemand());
                    return ResponseEntity.ok(preview);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Create a draft multi-zone supply delivery plan from selected canonical request IDs.
     */
    @PostMapping("/plans")
    public ResponseEntity<DeliveryPlanResponseDTO> createDeliveryPlan(@RequestBody CreateDeliveryPlanRequestDTO request) {
        log.info("API request to create draft delivery plan for {} requests",
                request != null && request.getRequestIds() != null ? request.getRequestIds().size() : 0);

        DeliveryPlanResponseDTO created = deliveryPlanningService.createDraftDeliveryPlan(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * View all supply delivery plans.
     */
    @GetMapping("/plans")
    public ResponseEntity<List<DeliveryPlanResponseDTO>> getAllDeliveryPlans() {
        return ResponseEntity.ok(deliveryPlanningService.getAllDeliveryPlans());
    }

    /**
     * View a specific delivery plan and its stops/allocations by ID.
     */
    @GetMapping("/plans/{planId}")
    public ResponseEntity<DeliveryPlanResponseDTO> getDeliveryPlanById(@PathVariable Long planId) {
        return deliveryPlanningService.getDeliveryPlanById(planId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Validate a draft delivery plan before approval.
     */
    @PostMapping("/plans/{planId}/validate")
    public ResponseEntity<PlanValidationResultDTO> validatePlan(@PathVariable Long planId) {
        PlanValidationResultDTO validation = deliveryPlanningService.validateDeliveryPlan(planId);
        return ResponseEntity.ok(validation);
    }

    /**
     * Approve a draft delivery plan, committing inventory reservations across source depots.
     */
    @PostMapping("/plans/{planId}/approve")
    public ResponseEntity<DeliveryPlanResponseDTO> approvePlan(
            @PathVariable Long planId,
            @RequestBody(required = false) PlanApprovalRequestDTO request) {

        String officerName = (request != null && request.getOfficerName() != null && !request.getOfficerName().isBlank())
                ? request.getOfficerName().trim()
                : "LOGISTICS_OFFICER";

        DeliveryPlanResponseDTO approved = deliveryPlanningService.approveDeliveryPlan(planId, officerName);
        return ResponseEntity.ok(approved);
    }

    /**
     * Reject a draft delivery plan.
     */
    @PostMapping("/plans/{planId}/reject")
    public ResponseEntity<DeliveryPlanResponseDTO> rejectPlan(
            @PathVariable Long planId,
            @RequestBody(required = false) PlanRejectionRequestDTO request) {

        String reason = (request != null && request.getReason() != null) ? request.getReason() : "Rejected by officer";
        String officerName = (request != null && request.getOfficerName() != null) ? request.getOfficerName() : "LOGISTICS_OFFICER";

        DeliveryPlanResponseDTO rejected = deliveryPlanningService.rejectDeliveryPlan(planId, reason, officerName);
        return ResponseEntity.ok(rejected);
    }

    /**
     * Reject an existing delivery plan and manually configure a new replacement delivery plan.
     */
    @PostMapping("/plans/{planId}/reject-and-create")
    public ResponseEntity<DeliveryPlanResponseDTO> rejectAndCreatePlan(
            @PathVariable Long planId,
            @RequestBody RejectAndCreatePlanRequestDTO request) {

        DeliveryPlanResponseDTO created = deliveryPlanningService.rejectAndCreatePlan(planId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Retrieve all logged delivery audit trail events.
     */
    @GetMapping("/audit-logs")
    public ResponseEntity<List<DeliveryAuditLogResponseDTO>> getDeliveryAuditLogs() {
        return ResponseEntity.ok(deliveryPlanningService.getDeliveryAuditLogs());
    }

    /**
     * Expire or cancel a delivery plan, releasing any active warehouse reservations back to available stock.
     */
    @PostMapping("/plans/{planId}/expire")
    public ResponseEntity<DeliveryPlanResponseDTO> expirePlan(
            @PathVariable Long planId,
            @RequestBody(required = false) PlanRejectionRequestDTO request) {

        String reason = (request != null && request.getReason() != null) ? request.getReason() : "Expired by officer";
        String officerName = (request != null && request.getOfficerName() != null) ? request.getOfficerName() : "LOGISTICS_OFFICER";

        DeliveryPlanResponseDTO expired = deliveryPlanningService.expireDeliveryPlan(planId, reason, officerName);
        return ResponseEntity.ok(expired);
    }

    // =========================================================================
    // FLEET MANAGEMENT ENDPOINTS
    // =========================================================================

    /**
     * List all registered delivery vehicles.
     */
    @GetMapping("/vehicles")
    public ResponseEntity<List<DeliveryVehicleResponseDTO>> getAllVehicles() {
        return ResponseEntity.ok(deliveryFleetService.getAllVehicles());
    }

    /**
     * List currently active and available delivery vehicles.
     */
    @GetMapping("/vehicles/available")
    public ResponseEntity<List<DeliveryVehicleResponseDTO>> getAvailableVehicles() {
        return ResponseEntity.ok(deliveryFleetService.getAvailableVehicles());
    }

    /**
     * View details of a specific delivery vehicle by ID.
     */
    @GetMapping("/vehicles/{vehicleId}")
    public ResponseEntity<DeliveryVehicleResponseDTO> getVehicleById(@PathVariable Long vehicleId) {
        return deliveryFleetService.getVehicleById(vehicleId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Register a new delivery vehicle into the supply fleet.
     */
    @PostMapping("/vehicles")
    public ResponseEntity<DeliveryVehicleResponseDTO> registerVehicle(@RequestBody RegisterVehicleRequestDTO request) {
        DeliveryVehicleResponseDTO created = deliveryFleetService.registerVehicle(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Update specifications of an existing delivery vehicle.
     */
    @PutMapping("/vehicles/{vehicleId}")
    public ResponseEntity<DeliveryVehicleResponseDTO> updateVehicle(
            @PathVariable Long vehicleId,
            @RequestBody UpdateVehicleRequestDTO request) {
        DeliveryVehicleResponseDTO updated = deliveryFleetService.updateVehicle(vehicleId, request);
        return ResponseEntity.ok(updated);
    }

    /**
     * Activate a delivery vehicle.
     */
    @PostMapping("/vehicles/{vehicleId}/activate")
    public ResponseEntity<DeliveryVehicleResponseDTO> activateVehicle(@PathVariable Long vehicleId) {
        DeliveryVehicleResponseDTO updated = deliveryFleetService.setVehicleActiveStatus(vehicleId, true);
        return ResponseEntity.ok(updated);
    }

    /**
     * Deactivate a delivery vehicle.
     */
    @PostMapping("/vehicles/{vehicleId}/deactivate")
    public ResponseEntity<DeliveryVehicleResponseDTO> deactivateVehicle(@PathVariable Long vehicleId) {
        DeliveryVehicleResponseDTO updated = deliveryFleetService.setVehicleActiveStatus(vehicleId, false);
        return ResponseEntity.ok(updated);
    }

    // =========================================================================
    // SIMULATED ROAD NETWORK ENDPOINTS
    // =========================================================================

    /**
     * View the simulated overland road network topology, nodes, and edge statuses.
     */
    @GetMapping("/road-network")
    public ResponseEntity<RoadNetworkDTO> getRoadNetwork() {
        return ResponseEntity.ok(roadNetworkService.getRoadNetwork());
    }

    /**
     * Block an overland road segment due to flood water, debris, or hazards.
     */
    @PostMapping("/road-network/block")
    public ResponseEntity<Void> blockRoad(@RequestBody RoadBlockRequestDTO request) {
        if (request != null) {
            roadNetworkService.blockRoad(request.getFromNode(), request.getToNode(), request.getReason());
        }
        return ResponseEntity.ok().build();
    }

    /**
     * Unblock an overland road segment.
     */
    @PostMapping("/road-network/unblock")
    public ResponseEntity<Void> unblockRoad(@RequestBody RoadBlockRequestDTO request) {
        if (request != null) {
            roadNetworkService.unblockRoad(request.getFromNode(), request.getToNode());
        }
        return ResponseEntity.ok().build();
    }

    /**
     * Reset the simulated road network to default unblocked state.
     */
    @PostMapping("/road-network/reset")
    public ResponseEntity<Void> resetRoadNetwork() {
        roadNetworkService.resetRoadNetwork();
        return ResponseEntity.ok().build();
    }

    /**
     * Compute point-to-point shortest road path between two locations via Dijkstra.
     */
    @GetMapping("/road-network/shortest-path")
    public ResponseEntity<RoadNetworkService.PathResult> getShortestPath(
            @RequestParam("from") String from,
            @RequestParam("to") String to) {
        return ResponseEntity.ok(roadNetworkService.findShortestPath(from, to));
    }

    // =========================================================================
    // CARGO SUITABILITY & ROUTE PREVIEW ENDPOINTS
    // =========================================================================

    /**
     * Preview cargo suitability of a vehicle for a delivery plan.
     */
    @GetMapping("/plans/{planId}/cargo-suitability/{vehicleId}")
    public ResponseEntity<CargoSuitabilityResultDTO> checkCargoSuitability(
            @PathVariable Long planId,
            @PathVariable Long vehicleId) {
        CargoSuitabilityResultDTO result = cargoSuitabilityService.checkSuitability(planId, vehicleId);
        return ResponseEntity.ok(result);
    }

    /**
     * Preview the optimized multi-stop overland route for an approved delivery plan.
     */
    @GetMapping("/plans/{planId}/route-preview")
    public ResponseEntity<OptimizedRouteDTO> previewRoute(@PathVariable Long planId) {
        OptimizedRouteDTO route = vehicleAssignmentService.previewRouteForPlan(planId);
        return ResponseEntity.ok(route);
    }

    // =========================================================================
    // VEHICLE ASSIGNMENT & RELEASE ENDPOINTS
    // =========================================================================

    /**
     * Assign a suitable vehicle to an APPROVED delivery plan and compute its overland route.
     * Note: Assignment is NOT dispatch and does not alter canonical request statuses.
     */
    @PostMapping("/plans/{planId}/assign-vehicle")
    public ResponseEntity<DeliveryPlanResponseDTO> assignVehicle(
            @PathVariable Long planId,
            @RequestBody AssignVehicleRequestDTO request) {

        if (request == null || request.getVehicleId() == null) {
            throw new IllegalArgumentException("Vehicle ID must be provided in request body");
        }

        DeliveryPlanResponseDTO updated = vehicleAssignmentService.assignVehicle(
                planId, request.getVehicleId(), request.getOfficerName());
        return ResponseEntity.ok(updated);
    }

    /**
     * Release an assigned vehicle from a delivery plan, restoring the vehicle's availability.
     */
    @PostMapping("/plans/{planId}/release-vehicle")
    public ResponseEntity<DeliveryPlanResponseDTO> releaseVehicle(
            @PathVariable Long planId,
            @RequestBody(required = false) PlanRejectionRequestDTO request) {

        String reason = (request != null && request.getReason() != null) ? request.getReason() : "Released by officer";
        String officerName = (request != null && request.getOfficerName() != null) ? request.getOfficerName() : "LOGISTICS_OFFICER";

        DeliveryPlanResponseDTO updated = vehicleAssignmentService.releaseVehicle(planId, reason, officerName);
        return ResponseEntity.ok(updated);
    }

    // =========================================================================
    // DELIVERY MISSION DISPATCH, EXECUTION & COMPLETION ENDPOINTS (PHASE 6)
    // =========================================================================

    /**
     * Deliberately dispatch an approved delivery plan as an active DeliveryMission.
     */
    @PostMapping("/plans/{planId}/dispatch")
    public ResponseEntity<DeliveryMissionResponseDTO> dispatchPlan(
            @PathVariable Long planId,
            @RequestBody(required = false) DispatchMissionRequestDTO request) {

        String officerName = (request != null && request.getOfficerName() != null)
                ? request.getOfficerName() : "LOGISTICS_OFFICER";
        String notes = (request != null) ? request.getNotes() : null;

        DeliveryMissionResponseDTO mission = deliveryExecutionService.dispatchPlan(planId, officerName, notes);
        return ResponseEntity.status(HttpStatus.CREATED).body(mission);
    }

    /**
     * Start active transit/execution of a dispatched mission.
     */
    @PostMapping("/missions/{missionId}/start")
    public ResponseEntity<DeliveryMissionResponseDTO> startMission(
            @PathVariable Long missionId,
            @RequestBody(required = false) StartMissionRequestDTO request) {

        String officerName = (request != null && request.getOfficerName() != null)
                ? request.getOfficerName() : "LOGISTICS_OPERATOR";

        DeliveryMissionResponseDTO mission = deliveryExecutionService.startMission(missionId, officerName);
        return ResponseEntity.ok(mission);
    }

    /**
     * View active delivery missions (DISPATCHED and IN_TRANSIT) formatted with
     * overland routing waypoints and vehicle marker positions for the Operations Map.
     */
    @GetMapping("/missions/active-map")
    public ResponseEntity<List<ActiveSupplyMissionMapDTO>> getActiveMissionsForMap() {
        List<ActiveSupplyMissionMapDTO> activeMissions = deliveryExecutionService.getActiveSupplyMissionsForMap();
        return ResponseEntity.ok(activeMissions);
    }

    /**
     * List all delivery missions, optionally filtered by status.
     */
    @GetMapping("/missions")
    public ResponseEntity<List<DeliveryMissionResponseDTO>> getMissions(
            @RequestParam(required = false) DeliveryStatus status) {

        List<DeliveryMissionResponseDTO> missions = deliveryExecutionService.getMissionsByStatus(status);
        return ResponseEntity.ok(missions);
    }

    /**
     * View an individual delivery mission by its ID.
     */
    @GetMapping("/missions/{missionId}")
    public ResponseEntity<DeliveryMissionResponseDTO> getMissionById(@PathVariable Long missionId) {
        return deliveryExecutionService.getMissionById(missionId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * View a delivery mission by its associated DeliveryPlan ID.
     */
    @GetMapping("/missions/plan/{planId}")
    public ResponseEntity<DeliveryMissionResponseDTO> getMissionByPlanId(@PathVariable Long planId) {
        return deliveryExecutionService.getMissionByPlanId(planId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * View ordered delivery stops for a designated mission.
     */
    @GetMapping("/missions/{missionId}/stops")
    public ResponseEntity<List<DeliveryStopResponseDTO>> getMissionStops(@PathVariable Long missionId) {
        List<DeliveryStopResponseDTO> stops = deliveryExecutionService.getMissionStops(missionId);
        return ResponseEntity.ok(stops);
    }

    /**
     * View a specific delivery stop within an active mission.
     */
    @GetMapping("/missions/{missionId}/stops/{stopId}")
    public ResponseEntity<DeliveryStopResponseDTO> getMissionStopById(
            @PathVariable Long missionId,
            @PathVariable Long stopId) {
        DeliveryStopResponseDTO stop = deliveryExecutionService.getMissionStopById(missionId, stopId);
        return ResponseEntity.ok(stop);
    }

    /**
     * Record vehicle arrival at a delivery stop in sequential order.
     */
    @PostMapping("/missions/{missionId}/stops/{stopId}/arrive")
    public ResponseEntity<DeliveryStopResponseDTO> markStopArrived(
            @PathVariable Long missionId,
            @PathVariable Long stopId,
            @RequestBody(required = false) StopActionRequestDTO request) {

        String officerName = (request != null && request.getOfficerName() != null)
                ? request.getOfficerName() : "LOGISTICS_OPERATOR";

        DeliveryStopResponseDTO stop = deliveryExecutionService.markStopArrived(missionId, stopId, officerName);
        return ResponseEntity.ok(stop);
    }

    /**
     * Record verified relief supply delivery outcome at an arrived stop for a canonical EmergencyRequest.
     */
    @PostMapping("/missions/{missionId}/stops/{stopId}/deliveries")
    public ResponseEntity<DeliveryRecordResponseDTO> recordDelivery(
            @PathVariable Long missionId,
            @PathVariable Long stopId,
            @RequestBody RecordDeliveryRequestDTO request) {

        DeliveryRecordResponseDTO record = deliveryExecutionService.recordDelivery(missionId, stopId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(record);
    }

    /**
     * View delivery records recorded at a specific stop.
     */
    @GetMapping("/missions/{missionId}/stops/{stopId}/deliveries")
    public ResponseEntity<List<DeliveryRecordResponseDTO>> getStopDeliveryRecords(
            @PathVariable Long missionId,
            @PathVariable Long stopId) {
        List<DeliveryRecordResponseDTO> records = deliveryExecutionService.getStopDeliveryRecords(missionId, stopId);
        return ResponseEntity.ok(records);
    }

    /**
     * View all delivery records across all stops in a mission.
     */
    @GetMapping("/missions/{missionId}/deliveries")
    public ResponseEntity<List<DeliveryRecordResponseDTO>> getMissionDeliveryRecords(@PathVariable Long missionId) {
        List<DeliveryRecordResponseDTO> records = deliveryExecutionService.getMissionDeliveryRecords(missionId);
        return ResponseEntity.ok(records);
    }

    /**
     * Mark an arrived stop as DELIVERED after delivery records have been saved.
     */
    @PostMapping("/missions/{missionId}/stops/{stopId}/mark-delivered")
    public ResponseEntity<DeliveryStopResponseDTO> markStopDelivered(
            @PathVariable Long missionId,
            @PathVariable Long stopId,
            @RequestBody(required = false) StopActionRequestDTO request) {

        String officerName = (request != null && request.getOfficerName() != null)
                ? request.getOfficerName() : "LOGISTICS_OFFICER";

        DeliveryStopResponseDTO stop = deliveryExecutionService.markStopDelivered(missionId, stopId, officerName);
        return ResponseEntity.ok(stop);
    }

    /**
     * Mark a delivery stop as FAILED with a mandatory failure reason.
     */
    @PostMapping("/missions/{missionId}/stops/{stopId}/mark-failed")
    public ResponseEntity<DeliveryStopResponseDTO> markStopFailed(
            @PathVariable Long missionId,
            @PathVariable Long stopId,
            @RequestBody StopActionRequestDTO request) {

        if (request == null || request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new IllegalArgumentException("Failure reason is mandatory when marking a stop FAILED");
        }

        String officerName = (request.getOfficerName() != null) ? request.getOfficerName() : "LOGISTICS_OFFICER";
        DeliveryStopResponseDTO stop = deliveryExecutionService.markStopFailed(missionId, stopId, request.getReason(), officerName);
        return ResponseEntity.ok(stop);
    }

    /**
     * Complete a mission once all planned delivery stops have reached DELIVERED or FAILED.
     */
    @PostMapping("/missions/{missionId}/complete")
    public ResponseEntity<DeliveryMissionResponseDTO> completeMission(
            @PathVariable Long missionId,
            @RequestBody(required = false) StopActionRequestDTO request) {

        String officerName = (request != null && request.getOfficerName() != null)
                ? request.getOfficerName() : "LOGISTICS_OFFICER";

        DeliveryMissionResponseDTO mission = deliveryExecutionService.completeMission(missionId, officerName);
        return ResponseEntity.ok(mission);
    }

    /**
     * Cancel an active or dispatched delivery mission with a mandatory cancellation reason.
     */
    @PostMapping("/missions/{missionId}/cancel")
    public ResponseEntity<DeliveryMissionResponseDTO> cancelMission(
            @PathVariable Long missionId,
            @RequestBody CancelMissionRequestDTO request) {

        if (request == null || request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new IllegalArgumentException("Cancellation reason is mandatory when cancelling a mission");
        }

        String officerName = (request.getOfficerName() != null) ? request.getOfficerName() : "LOGISTICS_OFFICER";
        DeliveryMissionResponseDTO mission = deliveryExecutionService.cancelMission(missionId, request.getReason(), officerName);
        return ResponseEntity.ok(mission);
    }
}


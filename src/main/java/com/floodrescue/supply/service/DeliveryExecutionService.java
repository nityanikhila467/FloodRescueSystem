package com.floodrescue.supply.service;

import com.floodrescue.supply.domain.enums.DeliveryStatus;
import com.floodrescue.supply.dto.ActiveSupplyMissionMapDTO;
import com.floodrescue.supply.dto.DeliveryMissionResponseDTO;
import com.floodrescue.supply.dto.DeliveryRecordResponseDTO;
import com.floodrescue.supply.dto.DeliveryStopResponseDTO;
import com.floodrescue.supply.dto.RecordDeliveryRequestDTO;

import java.util.List;
import java.util.Optional;

/**
 * Service interface governing the operational execution, dispatch, stop milestone tracking,
 * verified delivery recording, inventory consumption, and final completion of Supply Delivery Missions.
 */
public interface DeliveryExecutionService {

    /**
     * Deliberately dispatches an approved DeliveryPlan with an assigned vehicle as a live DeliveryMission.
     * Transitions fully allocated requests to ASSIGNED.
     *
     * @param planId      identifier of the approved DeliveryPlan
     * @param officerName name or identifier of dispatching officer
     * @param notes       optional dispatch notes
     * @return DeliveryMissionResponseDTO in DISPATCHED status
     */
    DeliveryMissionResponseDTO dispatchPlan(Long planId, String officerName, String notes);

    /**
     * Transitions a dispatched DeliveryMission to IN_TRANSIT as the vehicle begins active road transit.
     *
     * @param missionId   identifier of the delivery mission
     * @param officerName name or identifier of operator
     * @return DeliveryMissionResponseDTO in IN_TRANSIT status
     */
    DeliveryMissionResponseDTO startMission(Long missionId, String officerName);

    /**
     * Retrieves an individual DeliveryMission by its mission ID.
     */
    Optional<DeliveryMissionResponseDTO> getMissionById(Long missionId);

    /**
     * Retrieves the DeliveryMission execution entity associated with a DeliveryPlan.
     */
    Optional<DeliveryMissionResponseDTO> getMissionByPlanId(Long planId);

    /**
     * Lists all registered DeliveryMissions.
     */
    List<DeliveryMissionResponseDTO> getAllMissions();

    /**
     * Lists all DeliveryMissions filtered by operational execution status.
     */
    List<DeliveryMissionResponseDTO> getMissionsByStatus(DeliveryStatus status);

    /**
     * Retrieves the ordered delivery stops for a designated mission.
     */
    List<DeliveryStopResponseDTO> getMissionStops(Long missionId);

    /**
     * Retrieves an individual stop within an active delivery mission.
     */
    DeliveryStopResponseDTO getMissionStopById(Long missionId, Long stopId);

    /**
     * Records the physical arrival of the delivery vehicle at a planned delivery stop.
     * Enforces strict sequential ordering and transitions associated canonical requests to IN_PROGRESS.
     *
     * @param missionId   identifier of the active mission
     * @param stopId      identifier of the arrived stop
     * @param officerName name of the operator recording arrival
     * @return updated DeliveryStopResponseDTO in ARRIVED status
     */
    DeliveryStopResponseDTO markStopArrived(Long missionId, Long stopId, String officerName);

    /**
     * Records a verified relief supply delivery outcome at an arrived stop for a canonical EmergencyRequest.
     * Atomically validates canonical demand, deducts stock from source depot reservations, and resolves request if fully met.
     *
     * @param missionId identifier of the active mission
     * @param stopId    identifier of the arrived delivery stop
     * @param request   payload specifying canonical request ID, supply item type, delivered quantity, and notes
     * @return persisted DeliveryRecordResponseDTO
     */
    DeliveryRecordResponseDTO recordDelivery(Long missionId, Long stopId, RecordDeliveryRequestDTO request);

    /**
     * Retrieves all verified delivery outcome records recorded at a designated stop.
     */
    List<DeliveryRecordResponseDTO> getStopDeliveryRecords(Long missionId, Long stopId);

    /**
     * Retrieves all verified delivery records across all stops within a designated delivery mission.
     */
    List<DeliveryRecordResponseDTO> getMissionDeliveryRecords(Long missionId);

    /**
     * Marks an arrived stop as DELIVERED after all planned or feasible delivery records are recorded.
     * Releases any unfulfilled depot reservations belonging to this stop.
     *
     * @param missionId   identifier of the active mission
     * @param stopId      identifier of the delivery stop
     * @param officerName name of the officer confirming delivery completion
     * @return updated DeliveryStopResponseDTO in DELIVERED status
     */
    DeliveryStopResponseDTO markStopDelivered(Long missionId, Long stopId, String officerName);

    /**
     * Marks a stop as FAILED when delivery cannot occur (e.g. zone inaccessible, recipient relocated).
     * Requires a mandatory failure reason, releases reserved inventory, and returns unfulfilled requests to QUEUED.
     *
     * @param missionId   identifier of the active mission
     * @param stopId      identifier of the delivery stop
     * @param reason      mandatory explanation for stop failure
     * @param officerName name of the officer recording failure
     * @return updated DeliveryStopResponseDTO in FAILED status
     */
    DeliveryStopResponseDTO markStopFailed(Long missionId, Long stopId, String reason, String officerName);

    /**
     * Completes a delivery mission once all planned delivery stops have reached a terminal state (DELIVERED or FAILED).
     * Releases the delivery vehicle, marks the plan COMPLETED, and releases any unused depot reservations.
     *
     * @param missionId   identifier of the mission to complete
     * @param officerName name of the officer completing the mission
     * @return updated DeliveryMissionResponseDTO in DELIVERED status
     */
    DeliveryMissionResponseDTO completeMission(Long missionId, String officerName);

    /**
     * Cancels an active or dispatched delivery mission with a mandatory cancellation reason.
     * Releases the vehicle, releases all remaining warehouse reservations, and returns unfulfilled requests to QUEUED.
     *
     * @param missionId   identifier of the mission to cancel
     * @param reason      mandatory reason for cancellation
     * @param officerName name of the officer cancelling the mission
     * @return updated DeliveryMissionResponseDTO in CANCELLED status
     */
    DeliveryMissionResponseDTO cancelMission(Long missionId, String reason, String officerName);

    /**
     * Retrieves all active supply delivery missions (DISPATCHED and IN_TRANSIT) enriched with
     * land-road network routing, start depots, ordered stops, allocations, and vehicle coordinates
     * for authoritative display on the shared Operations Map.
     */
    List<ActiveSupplyMissionMapDTO> getActiveSupplyMissionsForMap();
}


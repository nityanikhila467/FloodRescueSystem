package com.floodrescue.supply.gateway;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.RequestType;
import com.floodrescue.supply.domain.enums.SupplyItemType;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Technology-neutral integration gateway interface communicating with Person 1's Emergency Reporting module.
 * Respects strict module boundaries:
 * Reads canonical EmergencyRequests from Person 1 without mutating their fields or schema,
 * isolates Person 3 from Person 1's internals, and delegates audited status transitions.
 */
public interface SupplyRequestGateway {

    /**
     * Retrieves an EmergencyRequest by its canonical request ID.
     */
    Optional<EmergencyRequest> getRequestById(Long requestId);

    /**
     * Lists all eligible food supply requests.
     */
    List<FoodRequest> getEligibleFoodRequests();

    /**
     * Lists all eligible water supply requests.
     */
    List<WaterRequest> getEligibleWaterRequests();

    /**
     * Lists all eligible medical supply requests.
     */
    List<MedicalRequest> getEligibleMedicalRequests();

    /**
     * Lists all eligible supply requests (FOOD, WATER, MEDICAL) waiting for relief fulfillment.
     */
    List<EmergencyRequest> getAllEligibleSupplyRequests();

    /**
     * Groups eligible supply requests by their canonical flood Zone.
     */
    Map<Zone, List<EmergencyRequest>> getEligibleRequestsGroupedByZone();

    /**
     * Extracts the canonical required quantity from an EmergencyRequest subtype:
     * - FoodRequest: foodPacketsRequired
     * - WaterRequest: waterLitresRequired
     * - MedicalRequest: medicalKitsRequired
     *
     * @param request the emergency request
     * @return the authoritative required quantity
     */
    double getCanonicalRequiredQuantity(EmergencyRequest request);

    /**
     * Maps an EmergencyRequest to Person 3's corresponding SupplyItemType:
     * - FoodRequest -> SupplyItemType.FOOD_RATIONS
     * - WaterRequest -> SupplyItemType.POTABLE_WATER
     * - MedicalRequest -> SupplyItemType.MEDICAL_KIT
     *
     * @param request the emergency request
     * @return matching SupplyItemType, or null if not a supply request
     */
    SupplyItemType getSupplyItemType(EmergencyRequest request);

    /**
     * Checks whether an EmergencyRequest is eligible for supply delivery planning:
     * - Request type must be FOOD, WATER, or MEDICAL
     * - Status must not be REJECTED, RESOLVED, or unassessed NEW with reviewRequired == true
     */
    boolean isEligibleSupplyRequest(EmergencyRequest request);

    /**
     * Safely transitions an EmergencyRequest's status through Person 1's repository and records an audit event.
     *
     * @param requestId ID of the request to transition
     * @param newStatus targeted RequestStatus
     * @param actor     authorized logistics officer or system actor
     * @param reason    detailed reason for status transition
     * @return true if transition was accepted and persisted
     */
    boolean transitionRequestStatus(Long requestId, RequestStatus newStatus, String actor, String reason);

    /**
     * Records an informational audit event in Person 1's history repository for a canonical request
     * without altering its lifecycle status or removing it from the priority queue.
     *
     * @param requestId ID of the emergency request
     * @param action    the action label (e.g. "SUPPLIES_RESERVED")
     * @param actor     the operator or system actor
     * @param details   detailed operational message
     * @return true if successfully recorded, false otherwise
     */
    boolean recordRequestAuditEvent(Long requestId, String action, String actor, String details);
}


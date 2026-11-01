package com.floodrescue.supply.service;

import com.floodrescue.supply.dto.CreateDeliveryPlanRequestDTO;
import com.floodrescue.supply.dto.DeliveryPlanResponseDTO;
import com.floodrescue.supply.dto.PlanValidationResultDTO;

import java.util.List;
import java.util.Optional;

/**
 * Service for multi-zone supply delivery planning, stop allocation,
 * plan validation, and authorized approval workflows.
 */
public interface DeliveryPlanningService {

    /**
     * Builds a draft multi-zone delivery plan from a list of eligible canonical request IDs.
     * Groups requests by flood Zone, estimates multi-depot sourcing, and detects shortages.
     * Keeps the plan in DRAFT status without reserving inventory.
     */
    DeliveryPlanResponseDTO createDraftDeliveryPlan(CreateDeliveryPlanRequestDTO request);

    /**
     * Retrieves all delivery plans.
     */
    List<DeliveryPlanResponseDTO> getAllDeliveryPlans();

    /**
     * Retrieves a delivery plan by its ID.
     */
    Optional<DeliveryPlanResponseDTO> getDeliveryPlanById(Long planId);

    /**
     * Validates a draft delivery plan against operational, zone, request, and inventory constraints.
     */
    PlanValidationResultDTO validateDeliveryPlan(Long planId);

    /**
     * Atomically validates and approves a draft delivery plan.
     * Commits two-phase inventory reservations across source depots and transitions
     * canonical requests to ASSIGNED status.
     *
     * @param planId      ID of the draft delivery plan
     * @param officerName name of the approving logistics officer
     * @return updated DeliveryPlanResponseDTO in APPROVED status
     */
    DeliveryPlanResponseDTO approveDeliveryPlan(Long planId, String officerName);

    /**
     * Rejects a draft delivery plan with a documented operational reason.
     *
     * @param planId      ID of the draft delivery plan
     * @param reason      reason for rejection
     * @param officerName name of the officer rejecting the plan
     * @return updated DeliveryPlanResponseDTO in REJECTED status
     */
    DeliveryPlanResponseDTO rejectDeliveryPlan(Long planId, String reason, String officerName);

    /**
     * Rejects an existing delivery plan and manually configures a replacement draft delivery plan.
     * Validates stop order, stock availability, vehicle capacity, and overland road accessibility.
     * Records the action, old plan, new plan, reason, actor, and timestamp in the delivery audit log.
     *
     * @param oldPlanId ID of the plan being rejected and replaced
     * @param request   payload specifying rejection reason, start depot, and ordered stops
     * @return DeliveryPlanResponseDTO of the newly created manual plan in DRAFT status
     */
    DeliveryPlanResponseDTO rejectAndCreatePlan(Long oldPlanId, com.floodrescue.supply.dto.RejectAndCreatePlanRequestDTO request);

    /**
     * Builds draft delivery plan(s) from eligible requests. If candidate strategy evaluation selects
     * split missions across multiple depots, creates and returns plans for each mission.
     *
     * @param request creation request
     * @return list of created DeliveryPlanResponseDTOs
     */
    List<DeliveryPlanResponseDTO> createDraftDeliveryPlans(CreateDeliveryPlanRequestDTO request);

    /**
     * Retrieves all recorded delivery audit log entries.
     */
    List<com.floodrescue.supply.dto.DeliveryAuditLogResponseDTO> getDeliveryAuditLogs();

    /**
     * Expires/cancels a delivery plan with a documented operational reason.
     * If the plan was APPROVED, atomically releases all active warehouse inventory reservations
     * back to available stock.
     *
     * @param planId      ID of the delivery plan to expire
     * @param reason      reason for expiration
     * @param officerName name of the officer expiring the plan
     * @return updated DeliveryPlanResponseDTO in EXPIRED status
     */
    DeliveryPlanResponseDTO expireDeliveryPlan(Long planId, String reason, String officerName);
}


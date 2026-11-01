package com.floodrescue.supply.service;

import com.floodrescue.model.enums.Severity;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.dto.EligibleSupplyRequestDTO;

import java.util.List;
import java.util.Optional;

/**
 * Service for reading and aggregating eligible canonical emergency requests
 * into a logistics supply planning view.
 */
public interface SupplyRequestIntakeService {

    /**
     * Retrieves all eligible emergency supply requests waiting for relief delivery.
     * Computes delivered progress and current warehouse stock availability.
     */
    List<EligibleSupplyRequestDTO> getEligibleSupplyRequests();

    /**
     * Retrieves eligible emergency supply requests filtered by zone ID, supply item type, and/or severity.
     */
    List<EligibleSupplyRequestDTO> getEligibleSupplyRequests(Integer zoneId, SupplyItemType supplyItemType, Severity severity);

    /**
     * Retrieves a single eligible emergency supply request by canonical request ID.
     */
    Optional<EligibleSupplyRequestDTO> getEligibleRequestById(Long requestId);

    /**
     * Computes the cumulative quantity already delivered for a specific canonical request.
     */
    double getDeliveredQuantity(Long requestId, SupplyItemType itemType);

    /**
     * Computes the cumulative quantity currently reserved in approved active delivery plans
     * for a specific canonical request and supply item type.
     */
    double getReservedQuantity(Long requestId, SupplyItemType itemType);

    /**
     * Computes the cumulative quantity currently reserved in approved active delivery plans,
     * excluding a specific delivery plan (e.g. during re-validation of that plan).
     */
    double getReservedQuantity(Long requestId, SupplyItemType itemType, Long excludePlanId);

    /**
     * Computes remaining unfulfilled demand for a specific canonical request:
     * remaining = max(0.0, originalRequired - deliveredQuantity - outstandingReservedQuantity)
     */
    double getRemainingDemand(Long requestId);

    /**
     * Computes remaining unfulfilled demand for a specific canonical request,
     * excluding a specific delivery plan's reservations:
     * remaining = max(0.0, originalRequired - deliveredQuantity - reservedQuantity(excludePlanId))
     */
    double getRemainingDemand(Long requestId, Long excludePlanId);
}


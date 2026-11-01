package com.floodrescue.supply.service;

import com.floodrescue.model.Zone;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.dto.DepotStockAllocationDTO;
import com.floodrescue.supply.dto.MultiDepotSourcingResultDTO;

import java.util.List;
import java.util.Map;

/**
 * Service interface for multi-depot inventory sourcing and stock allocation.
 * Identifies optimal multi-warehouse sourcing solutions and manages atomic allocation reservations.
 */
public interface MultiDepotSourcingService {

    /**
     * Advisory preview calculating how a requested demand for a supply item can be sourced
     * across active relief depots using legacy greedy stock-first criteria.
     * Preserved for backward compatibility.
     *
     * @param itemType          humanitarian supply item category
     * @param requestedQuantity total units demanded
     * @return MultiDepotSourcingResultDTO containing depot allocations and shortage metrics
     * @throws IllegalArgumentException if itemType is null or requestedQuantity <= 0
     */
    MultiDepotSourcingResultDTO previewSourcing(SupplyItemType itemType, double requestedQuantity);

    /**
     * Destination-aware and distance-aware preview calculating how a requested demand for a supply item
     * can be sourced across active relief depots for a specific target Zone.
     * Prioritizes lowest overland transport distance, followed by available inventory and depot ID.
     *
     * @param itemType          humanitarian supply item category
     * @param requestedQuantity total units demanded
     * @param destinationZone   target delivery Zone
     * @return MultiDepotSourcingResultDTO containing depot allocations and shortage metrics
     * @throws IllegalArgumentException if itemType is null or requestedQuantity <= 0
     */
    MultiDepotSourcingResultDTO previewSourcing(SupplyItemType itemType, double requestedQuantity, Zone destinationZone);

    /**
     * Destination-aware, distance-aware, and plan-contextual preview calculating stock allocation,
     * accounting for any stock already consumed/allocated in earlier stops within the same delivery plan.
     *
     * @param itemType               humanitarian supply item category
     * @param requestedQuantity      total units demanded
     * @param destinationZone        target delivery Zone (nullable for distance-blind fallback)
     * @param consumedStockByDepotId map of depotId -> quantity already allocated in this planning session
     * @return MultiDepotSourcingResultDTO containing depot allocations and shortage metrics
     * @throws IllegalArgumentException if itemType is null or requestedQuantity <= 0
     */
    MultiDepotSourcingResultDTO previewSourcing(SupplyItemType itemType, double requestedQuantity,
                                               Zone destinationZone, Map<Long, Double> consumedStockByDepotId);

    /**
     * Atomically commits and locks a proposed multi-depot stock allocation.
     *
     * Two-Phase Validation:
     * Validates that every allocated slice is still available in real-time before executing
     * reservations. If any depot's balance has dropped below the allocated amount, the entire
     * transaction is rolled back with zero partial state mutation.
     *
     * @param allocations list of depot allocation slices to reserve
     * @return list of updated DepotInventory records with committed reservations
     * @throws IllegalArgumentException if allocations list is null or empty
     * @throws IllegalStateException    if current stock at any depot is insufficient to honor the allocation
     */
    List<DepotInventory> reserveSourcingAllocation(List<DepotStockAllocationDTO> allocations);

    /**
     * Releases a previously reserved multi-depot allocation back to available stock.
     * Used when a planned delivery route is cancelled or expired.
     *
     * @param allocations list of depot allocation slices to release
     */
    void releaseSourcingAllocation(List<DepotStockAllocationDTO> allocations);
}


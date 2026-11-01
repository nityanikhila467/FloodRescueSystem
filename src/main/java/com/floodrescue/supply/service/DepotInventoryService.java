package com.floodrescue.supply.service;

import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.dto.CreateDepotRequestDTO;
import com.floodrescue.supply.dto.DepotResponseDTO;

import java.util.List;
import java.util.Optional;

/**
 * Service interface for managing relief supply depots and warehouse inventory balances.
 */
public interface DepotInventoryService {

    /**
     * Lists all operational, active relief supply depots.
     */
    List<Depot> getActiveDepots();

    /**
     * Retrieves an individual depot by its identifier.
     */
    Optional<Depot> getDepotById(Long depotId);

    /**
     * Persists or registers a new relief supply depot.
     */
    Depot saveDepot(Depot depot);

    /**
     * Creates and registers a new relief supply depot associated with a canonical Zone.
     * Enforces unique depot naming and valid Zone associations.
     *
     * @param request creation parameters
     * @return response DTO representing the newly created depot
     */
    DepotResponseDTO createDepot(CreateDepotRequestDTO request);

    /**
     * Retrieves all inventory stock records stored at a designated depot.
     */
    List<DepotInventory> getInventoryByDepotId(Long depotId);

    /**
     * Retrieves the specific stock record for a supply item type at a designated depot.
     */
    Optional<DepotInventory> getInventory(Long depotId, SupplyItemType itemType);

    /**
     * Queries stock records for a specific supply item type across all depots.
     */
    List<DepotInventory> getStockByItemType(SupplyItemType itemType);

    /**
     * Adds stock to a depot's inventory. Restocks existing record or creates a new entry.
     *
     * @param depotId  identifier of target depot
     * @param itemType supply item category
     * @param quantity quantity to add (must be positive)
     * @param unit     measurement unit (optional, defaults to item default)
     * @return updated or newly persisted DepotInventory entity
     */
    DepotInventory addStock(Long depotId, SupplyItemType itemType, double quantity, String unit);

    /**
     * Reserves stock at a depot for a planned delivery allocation.
     * Ensures atomic transfer from available to reserved stock.
     *
     * @param depotId  identifier of target depot
     * @param itemType supply item category
     * @param quantity quantity to lock (must be positive and <= availableQuantity)
     * @return updated DepotInventory entity
     * @throws IllegalArgumentException if quantity is zero, negative, or parameters invalid
     * @throws IllegalStateException    if available stock is insufficient to satisfy reservation
     */
    DepotInventory reserveStock(Long depotId, SupplyItemType itemType, double quantity);

    /**
     * Releases previously reserved stock back to available inventory.
     *
     * @param depotId  identifier of target depot
     * @param itemType supply item category
     * @param quantity quantity to return to available pool (must be positive)
     * @return updated DepotInventory entity
     */
    DepotInventory releaseStock(Long depotId, SupplyItemType itemType, double quantity);

    /**
     * Deducts stock from the reserved pool upon confirmed delivery dispatch or physical drop.
     *
     * @param depotId  identifier of target depot
     * @param itemType supply item category
     * @param quantity quantity consumed (must be positive and <= reservedQuantity)
     * @return updated DepotInventory entity
     * @throws IllegalStateException if reserved stock is less than deduction amount
     */
    DepotInventory deductStock(Long depotId, SupplyItemType itemType, double quantity);
}


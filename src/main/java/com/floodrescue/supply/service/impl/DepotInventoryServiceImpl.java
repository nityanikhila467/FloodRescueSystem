package com.floodrescue.supply.service.impl;

import com.floodrescue.model.Zone;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.dto.CreateDepotRequestDTO;
import com.floodrescue.supply.dto.DepotResponseDTO;
import com.floodrescue.supply.repository.DepotInventoryRepository;
import com.floodrescue.supply.repository.DepotRepository;
import com.floodrescue.supply.service.DepotInventoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Implementation of DepotInventoryService managing depots, inventory records,
 * and stock state transitions.
 */
@Service
@Transactional(readOnly = true)
public class DepotInventoryServiceImpl implements DepotInventoryService {

    private static final Logger log = LoggerFactory.getLogger(DepotInventoryServiceImpl.class);

    private final DepotRepository depotRepository;
    private final DepotInventoryRepository depotInventoryRepository;
    private final ZoneRepository zoneRepository;

    @Autowired
    public DepotInventoryServiceImpl(DepotRepository depotRepository,
                                     DepotInventoryRepository depotInventoryRepository,
                                     ZoneRepository zoneRepository) {
        this.depotRepository = depotRepository;
        this.depotInventoryRepository = depotInventoryRepository;
        this.zoneRepository = zoneRepository;
    }

    public DepotInventoryServiceImpl(DepotRepository depotRepository,
                                     DepotInventoryRepository depotInventoryRepository) {
        this(depotRepository, depotInventoryRepository, null);
    }

    @Override
    public List<Depot> getActiveDepots() {
        return depotRepository.findByActiveTrue();
    }

    @Override
    public Optional<Depot> getDepotById(Long depotId) {
        if (depotId == null) return Optional.empty();
        return depotRepository.findById(depotId);
    }

    @Override
    @Transactional
    public Depot saveDepot(Depot depot) {
        if (depot == null) {
            throw new IllegalArgumentException("Depot cannot be null");
        }
        return depotRepository.save(depot);
    }

    @Override
    @Transactional
    public DepotResponseDTO createDepot(CreateDepotRequestDTO request) {
        if (request == null) {
            throw new IllegalArgumentException("Create depot request payload cannot be null");
        }
        if (request.getDepotName() == null || request.getDepotName().trim().isEmpty()) {
            throw new IllegalArgumentException("Depot name cannot be null or empty");
        }
        String trimmedName = request.getDepotName().trim();
        if (trimmedName.length() > 100) {
            throw new IllegalArgumentException("Depot name cannot exceed 100 characters");
        }
        if (depotRepository.findByDepotName(trimmedName).isPresent()) {
            throw new IllegalArgumentException("A depot with name '" + trimmedName + "' already exists");
        }
        if (request.getZoneId() == null) {
            throw new IllegalArgumentException("Zone ID must be specified");
        }
        if (zoneRepository == null) {
            throw new IllegalStateException("ZoneRepository is not configured");
        }
        Zone zone = zoneRepository.findById(request.getZoneId())
                .orElseThrow(() -> new IllegalArgumentException("Zone not found with ID: " + request.getZoneId()));

        String address = request.getAddress() != null ? request.getAddress().trim() : null;
        if (address != null && address.length() > 255) {
            throw new IllegalArgumentException("Address cannot exceed 255 characters");
        }
        boolean active = request.getActive() != null ? request.getActive() : true;

        Depot depot = new Depot(trimmedName, address, zone, active);
        Depot saved = depotRepository.save(depot);
        log.info("Created new relief supply depot '{}' (ID #{}) in zone '{}'", saved.getDepotName(), saved.getDepotId(), zone.getZoneName());

        return DepotResponseDTO.fromEntity(saved, Collections.emptyList());
    }

    @Override
    public List<DepotInventory> getInventoryByDepotId(Long depotId) {
        if (depotId == null) {
            throw new IllegalArgumentException("Depot ID cannot be null");
        }
        return depotInventoryRepository.findByDepotDepotId(depotId);
    }

    @Override
    public Optional<DepotInventory> getInventory(Long depotId, SupplyItemType itemType) {
        if (depotId == null || itemType == null) {
            return Optional.empty();
        }
        return depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(depotId, itemType);
    }

    @Override
    public List<DepotInventory> getStockByItemType(SupplyItemType itemType) {
        if (itemType == null) {
            throw new IllegalArgumentException("SupplyItemType cannot be null");
        }
        return depotInventoryRepository.findBySupplyItemType(itemType);
    }

    @Override
    @Transactional
    public DepotInventory addStock(Long depotId, SupplyItemType itemType, double quantity, String unit) {
        validateQuantity(quantity, "restock");
        if (depotId == null) {
            throw new IllegalArgumentException("Depot ID cannot be null");
        }
        if (itemType == null) {
            throw new IllegalArgumentException("SupplyItemType cannot be null");
        }

        Depot depot = depotRepository.findById(depotId)
                .orElseThrow(() -> new IllegalArgumentException("Depot not found with ID: " + depotId));

        Optional<DepotInventory> existingOpt = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(depotId, itemType);

        DepotInventory inventory;
        if (existingOpt.isPresent()) {
            inventory = existingOpt.get();
            inventory.restock(quantity);
            if (unit != null && !unit.trim().isEmpty()) {
                inventory.setUnit(unit.trim());
            }
            log.info("Restocked {} {} of {} at Depot #{} ('{}'). New available balance: {}",
                    quantity, inventory.getUnit(), itemType, depotId, depot.getDepotName(), inventory.getAvailableQuantity());
        } else {
            String resolvedUnit = unit != null && !unit.trim().isEmpty() ? unit.trim() : itemType.getDefaultUnit();
            inventory = new DepotInventory(depot, itemType, quantity, 0.0, resolvedUnit);
            log.info("Initialized new inventory record for {} ({} {}) at Depot #{} ('{}')",
                    itemType, quantity, resolvedUnit, depotId, depot.getDepotName());
        }

        return depotInventoryRepository.save(inventory);
    }

    @Override
    @Transactional
    public DepotInventory reserveStock(Long depotId, SupplyItemType itemType, double quantity) {
        validateQuantity(quantity, "reservation");
        if (depotId == null || itemType == null) {
            throw new IllegalArgumentException("Depot ID and SupplyItemType cannot be null");
        }

        DepotInventory inventory = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(depotId, itemType)
                .orElseThrow(() -> new IllegalArgumentException("No inventory record found for item " + itemType + " at depot #" + depotId));

        if (inventory.getAvailableQuantity() < quantity) {
            throw new IllegalStateException(String.format(
                    "Insufficient available stock for %s at Depot #%d. Available: %.1f, Requested: %.1f",
                    itemType, depotId, inventory.getAvailableQuantity(), quantity));
        }

        boolean reserved = inventory.reserve(quantity);
        if (!reserved) {
            throw new IllegalStateException("Failed to reserve stock for " + itemType + " at depot #" + depotId);
        }

        log.info("Reserved {} {} of {} at Depot #{}. Remaining available: {}, Total reserved: {}",
                quantity, inventory.getUnit(), itemType, depotId, inventory.getAvailableQuantity(), inventory.getReservedQuantity());

        return depotInventoryRepository.save(inventory);
    }

    @Override
    @Transactional
    public DepotInventory releaseStock(Long depotId, SupplyItemType itemType, double quantity) {
        validateQuantity(quantity, "release");
        if (depotId == null || itemType == null) {
            throw new IllegalArgumentException("Depot ID and SupplyItemType cannot be null");
        }

        DepotInventory inventory = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(depotId, itemType)
                .orElseThrow(() -> new IllegalArgumentException("No inventory record found for item " + itemType + " at depot #" + depotId));

        if (inventory.getReservedQuantity() < quantity) {
            throw new IllegalArgumentException(String.format(
                    "Cannot release %.1f %s of %s at Depot #%d; reserved stock is only %.1f",
                    quantity, inventory.getUnit(), itemType, depotId, inventory.getReservedQuantity()));
        }

        inventory.release(quantity);
        log.info("Released {} {} of {} at Depot #{}. Available: {}, Reserved: {}",
                quantity, inventory.getUnit(), itemType, depotId, inventory.getAvailableQuantity(), inventory.getReservedQuantity());

        return depotInventoryRepository.save(inventory);
    }

    @Override
    @Transactional
    public DepotInventory deductStock(Long depotId, SupplyItemType itemType, double quantity) {
        validateQuantity(quantity, "deduction");
        if (depotId == null || itemType == null) {
            throw new IllegalArgumentException("Depot ID and SupplyItemType cannot be null");
        }

        DepotInventory inventory = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(depotId, itemType)
                .orElseThrow(() -> new IllegalArgumentException("No inventory record found for item " + itemType + " at depot #" + depotId));

        if (inventory.getReservedQuantity() < quantity) {
            throw new IllegalStateException(String.format(
                    "Cannot deduct %.1f %s of %s at Depot #%d; reserved stock is only %.1f",
                    quantity, inventory.getUnit(), itemType, depotId, inventory.getReservedQuantity()));
        }

        inventory.deduct(quantity);
        log.info("Deducted {} {} of {} at Depot #{}. Remaining reserved: {}",
                quantity, inventory.getUnit(), itemType, depotId, inventory.getReservedQuantity());

        return depotInventoryRepository.save(inventory);
    }

    private void validateQuantity(double quantity, String operation) {
        if (Double.isNaN(quantity) || Double.isInfinite(quantity) || quantity <= 0.0) {
            throw new IllegalArgumentException("Quantity for " + operation + " must be a positive finite number: " + quantity);
        }
    }
}

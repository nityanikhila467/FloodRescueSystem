package com.floodrescue.supply.service.impl;

import com.floodrescue.model.Zone;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.domain.value.SupplyShortage;
import com.floodrescue.supply.dto.DepotStockAllocationDTO;
import com.floodrescue.supply.dto.MultiDepotSourcingResultDTO;
import com.floodrescue.supply.repository.DepotInventoryRepository;
import com.floodrescue.supply.service.MultiDepotSourcingService;
import com.floodrescue.supply.service.RoadNetworkService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Implementation of MultiDepotSourcingService.
 * Executes destination-aware, distance-aware multi-warehouse sourcing calculations
 * and transactional two-phase allocation commits.
 */
@Service
@Transactional(readOnly = true)
public class MultiDepotSourcingServiceImpl implements MultiDepotSourcingService {

    private static final Logger log = LoggerFactory.getLogger(MultiDepotSourcingServiceImpl.class);

    private final DepotInventoryRepository depotInventoryRepository;
    private final RoadNetworkService roadNetworkService;

    public MultiDepotSourcingServiceImpl(DepotInventoryRepository depotInventoryRepository,
                                        RoadNetworkService roadNetworkService) {
        this.depotInventoryRepository = depotInventoryRepository;
        this.roadNetworkService = roadNetworkService;
    }

    @Override
    public MultiDepotSourcingResultDTO previewSourcing(SupplyItemType itemType, double requestedQuantity) {
        return previewSourcing(itemType, requestedQuantity, (Zone) null, null);
    }

    @Override
    public MultiDepotSourcingResultDTO previewSourcing(SupplyItemType itemType, double requestedQuantity, Zone destinationZone) {
        return previewSourcing(itemType, requestedQuantity, destinationZone, null);
    }

    @Override
    public MultiDepotSourcingResultDTO previewSourcing(SupplyItemType itemType, double requestedQuantity,
                                                       Zone destinationZone, Map<Long, Double> consumedStockByDepotId) {
        if (itemType == null) {
            throw new IllegalArgumentException("SupplyItemType cannot be null");
        }
        if (Double.isNaN(requestedQuantity) || Double.isInfinite(requestedQuantity) || requestedQuantity <= 0.0) {
            throw new IllegalArgumentException("Requested quantity must be a positive finite value: " + requestedQuantity);
        }

        log.info("Calculating multi-depot sourcing preview for {} {} of {} (destinationZone: {})",
                requestedQuantity, itemType.getDefaultUnit(), itemType,
                destinationZone != null ? destinationZone.getZoneName() : "unspecified");

        // 1. Query all stock records for the item category
        List<DepotInventory> candidates = depotInventoryRepository.findBySupplyItemType(itemType);

        record CandidateDepot(
                DepotInventory inventory,
                double effectiveAvailable,
                double distanceKm,
                double travelTimeMinutes
        ) {}

        List<CandidateDepot> eligible = new ArrayList<>();

        for (DepotInventory inv : candidates) {
            if (inv.getDepot() == null || !inv.getDepot().isActive()) {
                continue;
            }

            double available = inv.getAvailableQuantity();
            if (consumedStockByDepotId != null) {
                double consumed = consumedStockByDepotId.getOrDefault(inv.getDepot().getDepotId(), 0.0);
                available = Math.max(0.0, available - consumed);
            }

            if (available <= 0.0) {
                continue;
            }

            Depot depot = inv.getDepot();
            String depotName = depot.getDepotName();
            String connectedZone = depot.getZone() != null ? depot.getZone().getZoneName() : "Zone A";

            if (destinationZone != null && destinationZone.getZoneName() != null) {
                roadNetworkService.registerLocationIfAbsent(depotName, connectedZone);
                roadNetworkService.registerLocationIfAbsent(destinationZone.getZoneName(), destinationZone.getZoneName());

                RoadNetworkService.PathResult path = roadNetworkService.findShortestPath(depotName, destinationZone.getZoneName());
                if (!path.reachable()) {
                    log.warn("Depot #{} ('{}') is unreachable from destination '{}' - excluding from sourcing",
                            depot.getDepotId(), depotName, destinationZone.getZoneName());
                    continue; // Exclude unreachable depot (Requirement 9)
                }

                eligible.add(new CandidateDepot(inv, available, path.totalDistanceKm(), path.totalTravelTimeMinutes()));
            } else {
                eligible.add(new CandidateDepot(inv, available, 0.0, 0.0));
            }
        }

        // 2. Sort eligible candidates based on criteria
        List<CandidateDepot> sortedCandidates;
        if (destinationZone != null && destinationZone.getZoneName() != null) {
            // Distance-aware sorting:
            // Prefer lowest transport distance first,
            // then largest available stock descending,
            // then depotId ascending.
            sortedCandidates = eligible.stream()
                    .sorted(Comparator.comparingDouble(CandidateDepot::distanceKm)
                            .thenComparing(Comparator.comparingDouble(CandidateDepot::effectiveAvailable).reversed())
                            .thenComparing(c -> c.inventory().getDepot().getDepotId()))
                    .toList();
        } else {
            // Legacy greedy largest-stock first to minimize warehouse hops
            sortedCandidates = eligible.stream()
                    .sorted(Comparator.comparingDouble(CandidateDepot::effectiveAvailable).reversed()
                            .thenComparing(c -> c.inventory().getDepot().getDepotId()))
                    .toList();
        }

        // 3. Sequentially allocate stock across eligible depots
        double remainingDemand = requestedQuantity;
        double totalAllocated = 0.0;
        List<DepotStockAllocationDTO> allocations = new ArrayList<>();

        for (CandidateDepot candidate : sortedCandidates) {
            if (remainingDemand <= 0.0) {
                break;
            }

            double take = Math.min(remainingDemand, candidate.effectiveAvailable());
            if (take > 0.0) {
                allocations.add(new DepotStockAllocationDTO(
                        candidate.inventory().getDepot().getDepotId(),
                        candidate.inventory().getDepot().getDepotName(),
                        itemType,
                        take,
                        candidate.inventory().getUnit()
                ));
                totalAllocated += take;
                remainingDemand -= take;
            }
        }

        // 4. Compute shortage metrics
        SupplyShortage shortage = SupplyShortage.of(itemType, requestedQuantity, totalAllocated);
        boolean fullySourced = !shortage.hasShortage();

        log.info("Sourcing preview complete for {}: Demanded: {}, Sourced: {}, Fully Sourced: {}, Depots involved: {}",
                itemType, requestedQuantity, totalAllocated, fullySourced, allocations.size());

        return new MultiDepotSourcingResultDTO(
                itemType,
                requestedQuantity,
                totalAllocated,
                allocations,
                shortage,
                fullySourced,
                itemType.getDefaultUnit()
        );
    }

    @Override
    @Transactional
    public List<DepotInventory> reserveSourcingAllocation(List<DepotStockAllocationDTO> allocations) {
        if (allocations == null || allocations.isEmpty()) {
            throw new IllegalArgumentException("Allocations list cannot be null or empty");
        }

        log.info("Executing two-phase atomic reservation for {} depot allocation slices", allocations.size());

        // Phase 1: Real-Time Pre-Validation across ALL allocations
        // Guarantees that if ANY depot has experienced stock degradation, none are committed
        List<DepotInventory> inventoriesToLock = new ArrayList<>();

        for (DepotStockAllocationDTO alloc : allocations) {
            if (alloc == null || alloc.getDepotId() == null || alloc.getSupplyItemType() == null) {
                throw new IllegalArgumentException("Allocation slice contains invalid null parameters");
            }
            if (alloc.getAllocatedQuantity() <= 0.0) {
                throw new IllegalArgumentException("Allocated quantity must be positive: " + alloc.getAllocatedQuantity());
            }

            DepotInventory inventory = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(
                            alloc.getDepotId(), alloc.getSupplyItemType())
                    .orElseThrow(() -> new IllegalStateException(String.format(
                            "Cannot commit reservation: Inventory record for %s not found at Depot #%d",
                            alloc.getSupplyItemType(), alloc.getDepotId())));

            if (inventory.getAvailableQuantity() < alloc.getAllocatedQuantity()) {
                throw new IllegalStateException(String.format(
                        "Cannot commit reservation: Depot #%d ('%s') has insufficient stock for %s. Required: %.1f, Available: %.1f",
                        alloc.getDepotId(), alloc.getDepotName(), alloc.getSupplyItemType(),
                        alloc.getAllocatedQuantity(), inventory.getAvailableQuantity()));
            }

            inventoriesToLock.add(inventory);
        }

        // Phase 2: Commit Reservations Atomically
        List<DepotInventory> updatedInventories = new ArrayList<>();
        for (int i = 0; i < allocations.size(); i++) {
            DepotStockAllocationDTO alloc = allocations.get(i);
            DepotInventory inventory = inventoriesToLock.get(i);

            boolean success = inventory.reserve(alloc.getAllocatedQuantity());
            if (!success) {
                throw new IllegalStateException("Failed to reserve " + alloc.getAllocatedQuantity() + " at Depot #" + alloc.getDepotId());
            }

            updatedInventories.add(depotInventoryRepository.save(inventory));
            log.info("Committed reservation of {} {} at Depot #{} ('{}'). Remaining available: {}",
                    alloc.getAllocatedQuantity(), inventory.getUnit(), alloc.getDepotId(),
                    inventory.getDepot().getDepotName(), inventory.getAvailableQuantity());
        }

        return updatedInventories;
    }

    @Override
    @Transactional
    public void releaseSourcingAllocation(List<DepotStockAllocationDTO> allocations) {
        if (allocations == null || allocations.isEmpty()) {
            return;
        }

        log.info("Releasing {} depot allocation slices back to available stock", allocations.size());

        for (DepotStockAllocationDTO alloc : allocations) {
            if (alloc != null && alloc.getDepotId() != null && alloc.getSupplyItemType() != null && alloc.getAllocatedQuantity() > 0.0) {
                depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(alloc.getDepotId(), alloc.getSupplyItemType())
                        .ifPresent(inv -> {
                            inv.release(alloc.getAllocatedQuantity());
                            depotInventoryRepository.save(inv);
                            log.info("Released {} {} back to available at Depot #{}",
                                    alloc.getAllocatedQuantity(), inv.getUnit(), alloc.getDepotId());
                        });
            }
        }
    }
}


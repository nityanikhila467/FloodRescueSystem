package com.floodrescue.supply.service.impl;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.domain.value.CargoLoad;
import com.floodrescue.supply.dto.DeliveryPlanCandidateDTO;
import com.floodrescue.supply.gateway.SupplyRequestGateway;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import com.floodrescue.supply.repository.DepotInventoryRepository;
import com.floodrescue.supply.repository.DepotRepository;
import com.floodrescue.supply.service.DeliveryCandidateRoutingService;
import com.floodrescue.supply.service.RoadNetworkService;
import com.floodrescue.supply.service.SupplyRequestIntakeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Implementation of DeliveryCandidateRoutingService.
 * Evaluates Candidate A (Single Depot), Candidate B (Split Missions per Depot),
 * and Candidate C (Multi-Pickup Tour with Optimal Sequencing).
 * Validates stock, vehicle capacity, blocked roads, and free vehicle counts.
 * Chooses the lowest total distance, then lowest travel time, with documented tie-breakers.
 */
@Service
@Transactional(readOnly = true)
public class DeliveryCandidateRoutingServiceImpl implements DeliveryCandidateRoutingService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryCandidateRoutingServiceImpl.class);

    private final DepotRepository depotRepository;
    private final DepotInventoryRepository depotInventoryRepository;
    private final DeliveryVehicleRepository deliveryVehicleRepository;
    private final RoadNetworkService roadNetworkService;
    private final SupplyRequestGateway supplyRequestGateway;
    private final SupplyRequestIntakeService supplyRequestIntakeService;

    public DeliveryCandidateRoutingServiceImpl(DepotRepository depotRepository,
                                               DepotInventoryRepository depotInventoryRepository,
                                               DeliveryVehicleRepository deliveryVehicleRepository,
                                               RoadNetworkService roadNetworkService,
                                               SupplyRequestGateway supplyRequestGateway,
                                               SupplyRequestIntakeService supplyRequestIntakeService) {
        this.depotRepository = depotRepository;
        this.depotInventoryRepository = depotInventoryRepository;
        this.deliveryVehicleRepository = deliveryVehicleRepository;
        this.roadNetworkService = roadNetworkService;
        this.supplyRequestGateway = supplyRequestGateway;
        this.supplyRequestIntakeService = supplyRequestIntakeService;
    }

    @Override
    public CandidateEvaluationResult evaluateCandidates(List<EmergencyRequest> requests, Long requestedStartDepotId) {
        if (requests == null || requests.isEmpty()) {
            throw new IllegalArgumentException("Cannot evaluate delivery candidates: Request list is empty");
        }

        // 1. Analyze Demands
        Map<SupplyItemType, Double> totalDemandByItem = new HashMap<>();
        Map<Integer, List<EmergencyRequest>> requestsByZoneId = new LinkedHashMap<>();

        int totalFoodPackets = 0;
        double totalWaterLitres = 0.0;
        int totalMedicalKits = 0;

        for (EmergencyRequest req : requests) {
            SupplyItemType itemType = supplyRequestGateway.getSupplyItemType(req);
            double remainingDemand = supplyRequestIntakeService.getRemainingDemand(req.getRequestId());
            if (remainingDemand <= 0.0) continue;

            totalDemandByItem.merge(itemType, remainingDemand, Double::sum);

            if (itemType == SupplyItemType.FOOD_RATIONS) {
                totalFoodPackets += (int) Math.round(remainingDemand);
            } else if (itemType == SupplyItemType.POTABLE_WATER) {
                totalWaterLitres += remainingDemand;
            } else if (itemType == SupplyItemType.MEDICAL_KIT) {
                totalMedicalKits += (int) Math.round(remainingDemand);
            }

            if (req.getZone() != null) {
                requestsByZoneId.computeIfAbsent(req.getZone().getZoneId(), k -> new ArrayList<>()).add(req);
            }
        }

        CargoLoad totalCargoLoad = CargoLoad.compute(totalFoodPackets, totalWaterLitres, totalMedicalKits);

        // 2. Query Fleet Availability
        List<DeliveryVehicle> allVehicles = deliveryVehicleRepository.findAll();
        List<DeliveryVehicle> availableVehicles = deliveryVehicleRepository.findByActiveTrueAndAvailableTrue();
        int freeVehicleCount = availableVehicles.size();
        long totalVehiclesInFleet = allVehicles.size();

        // 3. Query Active Depots
        List<Depot> activeDepots = depotRepository.findByActiveTrue();
        if (activeDepots.isEmpty()) {
            throw new IllegalStateException("No active depots found in the system");
        }

        // Ensure all depots and zones are registered in road network
        for (Depot d : activeDepots) {
            String zoneName = d.getZone() != null ? d.getZone().getZoneName() : "Zone A";
            roadNetworkService.registerLocationIfAbsent(d.getDepotName(), zoneName);
        }
        for (List<EmergencyRequest> zReqs : requestsByZoneId.values()) {
            Zone z = zReqs.get(0).getZone();
            roadNetworkService.registerLocationIfAbsent(z.getZoneName(), z.getZoneName());
        }

        List<EvaluatedCandidateInternal> evaluatedList = new ArrayList<>();

        // =========================================================================
        // CANDIDATE A: One depot supplies all demands (if its stock covers them)
        // =========================================================================
        for (Depot depot : activeDepots) {
            EvaluatedCandidateInternal candA = evaluateCandidateA(
                    depot, totalDemandByItem, totalCargoLoad, requestsByZoneId,
                    freeVehicleCount, totalVehiclesInFleet, availableVehicles, allVehicles);
            evaluatedList.add(candA);
        }

        // =========================================================================
        // CANDIDATE B: Split into one mission per depot, each serving zones nearest that depot
        // =========================================================================
        EvaluatedCandidateInternal candB = evaluateCandidateB(
                activeDepots, requestsByZoneId, freeVehicleCount, totalVehiclesInFleet, availableVehicles, allVehicles);
        if (candB != null) {
            evaluatedList.add(candB);
        }

        // =========================================================================
        // CANDIDATE C: Multi-pickup tour with stops in the best order
        // =========================================================================
        EvaluatedCandidateInternal candC = evaluateCandidateC(
                activeDepots, totalDemandByItem, totalCargoLoad, requestsByZoneId,
                freeVehicleCount, totalVehiclesInFleet, availableVehicles, allVehicles, requestedStartDepotId);
        if (candC != null) {
            evaluatedList.add(candC);
        }

        // =========================================================================
        // CANDIDATE SELECTION & DOCUMENTED TIE-BREAKER
        // =========================================================================
        List<EvaluatedCandidateInternal> feasibleCandidates = evaluatedList.stream()
                .filter(c -> c.dto.isFeasible())
                .sorted(Comparator.comparingDouble((EvaluatedCandidateInternal c) -> c.dto.getTotalDistanceKm())
                        .thenComparingDouble(c -> c.dto.getTotalTravelTimeMinutes())
                        .thenComparingInt(c -> c.dto.getVehiclesNeeded())
                        .thenComparing(c -> getStrategyPriority(c.dto.getCandidateType())))
                .toList();

        if (feasibleCandidates.isEmpty()) {
            String allReasons = evaluatedList.stream()
                    .map(c -> c.dto.getName() + ": " + c.dto.getRejectionReason())
                    .collect(Collectors.joining("; "));
            throw new IllegalStateException("Cannot create delivery plan: No feasible candidate routing strategy found. Rejection reasons: " + allReasons);
        }

        EvaluatedCandidateInternal best = feasibleCandidates.get(0);
        best.dto.setSelected(true);

        String selectionReason = String.format("Selected %s (%s): Minimal route distance (%.1f km, ~%.0f mins). Tie-breaker policy: lowest distance -> lowest time -> fewer vehicles -> strategy priority (Single Depot > Multi-Pickup > Split Missions).",
                best.dto.getName(), best.dto.getCandidateType(), best.dto.getTotalDistanceKm(), best.dto.getTotalTravelTimeMinutes());
        best.dto.setSelectionReason(selectionReason);

        List<DeliveryPlanCandidateDTO> allDTOs = evaluatedList.stream()
                .map(c -> c.dto)
                .toList();

        return new CandidateEvaluationResult(best.blueprint, allDTOs, selectionReason);
    }

    private int getStrategyPriority(String candidateType) {
        return switch (candidateType) {
            case "SINGLE_DEPOT" -> 1;
            case "MULTI_PICKUP_TOUR" -> 2;
            case "SPLIT_MISSIONS" -> 3;
            default -> 4;
        };
    }

    // -------------------------------------------------------------------------
    // Candidate A: Single Depot Covering All Demands
    // -------------------------------------------------------------------------
    private EvaluatedCandidateInternal evaluateCandidateA(
            Depot depot,
            Map<SupplyItemType, Double> totalDemands,
            CargoLoad totalCargoLoad,
            Map<Integer, List<EmergencyRequest>> requestsByZoneId,
            int freeVehicleCount,
            long totalVehiclesInFleet,
            List<DeliveryVehicle> availableVehicles,
            List<DeliveryVehicle> allVehicles) {

        String name = "Candidate A (" + depot.getDepotName() + ")";
        DeliveryPlanCandidateDTO dto = new DeliveryPlanCandidateDTO(
                "SINGLE_DEPOT",
                name,
                List.of(depot.getDepotName()),
                null,
                0.0,
                0.0,
                1,
                true,
                null
        );

        // 1. Check stock sufficiency at this single depot
        for (Map.Entry<SupplyItemType, Double> entry : totalDemands.entrySet()) {
            SupplyItemType itemType = entry.getKey();
            double required = entry.getValue();
            var invOpt = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(depot.getDepotId(), itemType);
            double available = invOpt.map(DepotInventory::getAvailableQuantity).orElse(0.0);
            if (available < required) {
                dto.setFeasible(false);
                dto.setRejectionReason(String.format("Insufficient stock at %s for %s (Requires: %.1f, Available: %.1f)",
                        depot.getDepotName(), itemType, required, available));
                return new EvaluatedCandidateInternal(dto, null);
            }
        }

        // 2. Check vehicle cargo capacity
        List<DeliveryVehicle> vehiclePool = !availableVehicles.isEmpty() ? availableVehicles : allVehicles;
        if (!vehiclePool.isEmpty()) {
            boolean fitsVehicle = vehiclePool.stream().anyMatch(v ->
                    totalCargoLoad.getTotalWeightKg() <= v.getMaxCargoWeightKg() &&
                    totalCargoLoad.getTotalVolumeM3() <= v.getMaxCargoVolumeM3()
            );
            if (!fitsVehicle) {
                double maxWeight = vehiclePool.stream().mapToDouble(DeliveryVehicle::getMaxCargoWeightKg).max().orElse(0.0);
                dto.setFeasible(false);
                dto.setRejectionReason(String.format("Cargo weight (%.1f kg) exceeds vehicle maximum capacity (%.1f kg)",
                        totalCargoLoad.getTotalWeightKg(), maxWeight));
                return new EvaluatedCandidateInternal(dto, null);
            }
        }

        // 4. Compute Dijkstra route from depot through all demand zones in optimal order
        List<Zone> zonesToVisit = requestsByZoneId.values().stream()
                .map(list -> list.get(0).getZone())
                .toList();

        List<Zone> optimalZoneOrder = optimizeZoneSequence(depot.getDepotName(), zonesToVisit);
        double totalDistance = 0.0;
        double totalTime = 0.0;
        String prevLoc = depot.getDepotName();
        List<String> routeSegments = new ArrayList<>();
        routeSegments.add(depot.getDepotName());

        for (Zone z : optimalZoneOrder) {
            RoadNetworkService.PathResult leg = roadNetworkService.findShortestPath(prevLoc, z.getZoneName());
            if (!leg.reachable()) {
                dto.setFeasible(false);
                dto.setRejectionReason(String.format("Road blocked or impassable on leg %s -> %s: %s",
                        prevLoc, z.getZoneName(), leg.errorMessage()));
                return new EvaluatedCandidateInternal(dto, null);
            }
            totalDistance += leg.totalDistanceKm();
            totalTime += leg.totalTravelTimeMinutes();
            routeSegments.add(z.getZoneName());
            prevLoc = z.getZoneName();
        }

        dto.setTotalDistanceKm(Math.round(totalDistance * 10.0) / 10.0);
        dto.setTotalTravelTimeMinutes(Math.round(totalTime * 10.0) / 10.0);
        dto.setRouteSummary(String.join(" -> ", routeSegments) + String.format(" (%.1f km, ~%.0f mins)", totalDistance, totalTime));

        // Build Blueprint
        List<OrderedStopDef> stops = new ArrayList<>();
        int seq = 1;
        for (Zone z : optimalZoneOrder) {
            List<EmergencyRequest> zReqs = requestsByZoneId.get(z.getZoneId());
            List<StopItemAllocationDef> allocs = new ArrayList<>();
            for (EmergencyRequest req : zReqs) {
                SupplyItemType it = supplyRequestGateway.getSupplyItemType(req);
                double rem = supplyRequestIntakeService.getRemainingDemand(req.getRequestId());
                allocs.add(new StopItemAllocationDef(req.getRequestId(), it, rem, rem, it.getDefaultUnit(), depot.getDepotId()));
            }
            stops.add(new OrderedStopDef(seq++, z, allocs));
        }

        Map<String, Double> depotAllocations = new LinkedHashMap<>();
        for (Map.Entry<SupplyItemType, Double> entry : totalDemands.entrySet()) {
            depotAllocations.put(depot.getDepotId() + ":" + entry.getKey().name(), entry.getValue());
        }

        CandidatePlanBlueprint blueprint = new CandidatePlanBlueprint(
                dto, depot, stops, depotAllocations, Collections.emptyList()
        );

        return new EvaluatedCandidateInternal(dto, blueprint);
    }

    // -------------------------------------------------------------------------
    // Candidate B: Split into One Mission per Depot (serving nearest zones)
    // -------------------------------------------------------------------------
    private EvaluatedCandidateInternal evaluateCandidateB(
            List<Depot> activeDepots,
            Map<Integer, List<EmergencyRequest>> requestsByZoneId,
            int freeVehicleCount,
            long totalVehiclesInFleet,
            List<DeliveryVehicle> availableVehicles,
            List<DeliveryVehicle> allVehicles) {

        // For each zone, find nearest active depot that has stock for its requests
        Map<Depot, List<Zone>> zonesPerDepot = new LinkedHashMap<>();

        for (List<EmergencyRequest> zReqs : requestsByZoneId.values()) {
            Zone zone = zReqs.get(0).getZone();
            Depot nearestDepotWithStock = null;
            double minDistance = Double.POSITIVE_INFINITY;

            for (Depot d : activeDepots) {
                // Check if this depot has at least some stock for this zone's needs
                boolean hasStock = zReqs.stream().allMatch(r -> {
                    SupplyItemType it = supplyRequestGateway.getSupplyItemType(r);
                    double dem = supplyRequestIntakeService.getRemainingDemand(r.getRequestId());
                    double avail = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(d.getDepotId(), it)
                            .map(DepotInventory::getAvailableQuantity).orElse(0.0);
                    return avail >= dem;
                });

                if (hasStock) {
                    RoadNetworkService.PathResult pr = roadNetworkService.findShortestPath(d.getDepotName(), zone.getZoneName());
                    if (pr.reachable() && pr.totalDistanceKm() < minDistance) {
                        minDistance = pr.totalDistanceKm();
                        nearestDepotWithStock = d;
                    }
                }
            }

            if (nearestDepotWithStock != null) {
                zonesPerDepot.computeIfAbsent(nearestDepotWithStock, k -> new ArrayList<>()).add(zone);
            }
        }

        int distinctDepots = zonesPerDepot.size();
        if (distinctDepots < 2) {
            // Cannot split into multiple missions if only 1 depot is involved
            return null;
        }

        String name = "Candidate B (Split Missions: " + distinctDepots + " Depots)";
        List<String> depotNames = zonesPerDepot.keySet().stream().map(Depot::getDepotName).toList();
        DeliveryPlanCandidateDTO dto = new DeliveryPlanCandidateDTO(
                "SPLIT_MISSIONS",
                name,
                depotNames,
                null,
                0.0,
                0.0,
                distinctDepots,
                true,
                null
        );

        // 1. Check free vehicle count: Needs distinctDepots vehicles
        if (totalVehiclesInFleet > 0 && freeVehicleCount < distinctDepots) {
            dto.setFeasible(false);
            dto.setRejectionReason(String.format("needs %d vehicles, only %d free", distinctDepots, freeVehicleCount));
            return new EvaluatedCandidateInternal(dto, null);
        }

        double totalDistanceAllMissions = 0.0;
        double totalTimeAllMissions = 0.0;
        List<String> missionSummaries = new ArrayList<>();
        List<CandidatePlanBlueprint> splitBlueprints = new ArrayList<>();

        for (Map.Entry<Depot, List<Zone>> entry : zonesPerDepot.entrySet()) {
            Depot d = entry.getKey();
            List<Zone> assignedZones = entry.getValue();

            // Calculate cargo for this mission
            int food = 0;
            double water = 0.0;
            int med = 0;
            for (Zone z : assignedZones) {
                for (EmergencyRequest r : requestsByZoneId.get(z.getZoneId())) {
                    SupplyItemType it = supplyRequestGateway.getSupplyItemType(r);
                    double dem = supplyRequestIntakeService.getRemainingDemand(r.getRequestId());
                    if (it == SupplyItemType.FOOD_RATIONS) food += (int) Math.round(dem);
                    else if (it == SupplyItemType.POTABLE_WATER) water += dem;
                    else if (it == SupplyItemType.MEDICAL_KIT) med += (int) Math.round(dem);
                }
            }
            CargoLoad missionLoad = CargoLoad.compute(food, water, med);

            List<DeliveryVehicle> vehiclePool = !availableVehicles.isEmpty() ? availableVehicles : allVehicles;
            if (!vehiclePool.isEmpty()) {
                boolean fits = vehiclePool.stream().anyMatch(v ->
                        missionLoad.getTotalWeightKg() <= v.getMaxCargoWeightKg() &&
                        missionLoad.getTotalVolumeM3() <= v.getMaxCargoVolumeM3()
                );
                if (!fits) {
                    dto.setFeasible(false);
                    dto.setRejectionReason(String.format("Cargo for depot %s (%.1f kg) exceeds vehicle capacity",
                            d.getDepotName(), missionLoad.getTotalWeightKg()));
                    return new EvaluatedCandidateInternal(dto, null);
                }
            }

            // Route for this mission
            List<Zone> optimalOrder = optimizeZoneSequence(d.getDepotName(), assignedZones);
            double misDist = 0.0;
            double misTime = 0.0;
            String prev = d.getDepotName();
            List<String> routeSegs = new ArrayList<>();
            routeSegs.add(d.getDepotName());

            for (Zone z : optimalOrder) {
                RoadNetworkService.PathResult leg = roadNetworkService.findShortestPath(prev, z.getZoneName());
                if (!leg.reachable()) {
                    dto.setFeasible(false);
                    dto.setRejectionReason(String.format("Road blocked on split mission from %s: %s", d.getDepotName(), leg.errorMessage()));
                    return new EvaluatedCandidateInternal(dto, null);
                }
                misDist += leg.totalDistanceKm();
                misTime += leg.totalTravelTimeMinutes();
                routeSegs.add(z.getZoneName());
                prev = z.getZoneName();
            }

            totalDistanceAllMissions += misDist;
            totalTimeAllMissions += misTime;
            missionSummaries.add(String.format("Mission %d (%s): %s (%.1f km)",
                    missionSummaries.size() + 1, d.getDepotName(), String.join(" -> ", routeSegs), misDist));

            // Mission Blueprint
            List<OrderedStopDef> stops = new ArrayList<>();
            int seq = 1;
            Map<String, Double> missionDepotAllocs = new LinkedHashMap<>();

            for (Zone z : optimalOrder) {
                List<EmergencyRequest> zReqs = requestsByZoneId.get(z.getZoneId());
                List<StopItemAllocationDef> allocs = new ArrayList<>();
                for (EmergencyRequest req : zReqs) {
                    SupplyItemType it = supplyRequestGateway.getSupplyItemType(req);
                    double dem = supplyRequestIntakeService.getRemainingDemand(req.getRequestId());
                    allocs.add(new StopItemAllocationDef(req.getRequestId(), it, dem, dem, it.getDefaultUnit(), d.getDepotId()));
                    missionDepotAllocs.merge(d.getDepotId() + ":" + it.name(), dem, Double::sum);
                }
                stops.add(new OrderedStopDef(seq++, z, allocs));
            }

            DeliveryPlanCandidateDTO misDTO = new DeliveryPlanCandidateDTO(
                    "SPLIT_SUB_MISSION",
                    "Mission (" + d.getDepotName() + ")",
                    List.of(d.getDepotName()),
                    String.join(" -> ", routeSegs),
                    Math.round(misDist * 10.0) / 10.0,
                    Math.round(misTime * 10.0) / 10.0,
                    1,
                    true,
                    null
            );

            splitBlueprints.add(new CandidatePlanBlueprint(misDTO, d, stops, missionDepotAllocs, Collections.emptyList()));
        }

        dto.setTotalDistanceKm(Math.round(totalDistanceAllMissions * 10.0) / 10.0);
        dto.setTotalTravelTimeMinutes(Math.round(totalTimeAllMissions * 10.0) / 10.0);
        dto.setRouteSummary(String.join(" | ", missionSummaries) + String.format(" (Total: %.1f km, %d vehicles)", totalDistanceAllMissions, distinctDepots));

        // Primary blueprint points to the first split mission, with splitMissionBlueprints containing all
        CandidatePlanBlueprint primaryBlueprint = new CandidatePlanBlueprint(
                dto,
                splitBlueprints.get(0).sourceDepot(),
                splitBlueprints.get(0).stops(),
                splitBlueprints.get(0).depotAllocations(),
                splitBlueprints
        );

        return new EvaluatedCandidateInternal(dto, primaryBlueprint);
    }

    // -------------------------------------------------------------------------
    // Candidate C: Multi-Pickup Tour (Best Stop Order)
    // -------------------------------------------------------------------------
    private EvaluatedCandidateInternal evaluateCandidateC(
            List<Depot> activeDepots,
            Map<SupplyItemType, Double> totalDemands,
            CargoLoad totalCargoLoad,
            Map<Integer, List<EmergencyRequest>> requestsByZoneId,
            int freeVehicleCount,
            long totalVehiclesInFleet,
            List<DeliveryVehicle> availableVehicles,
            List<DeliveryVehicle> allVehicles,
            Long requestedStartDepotId) {

        // Multi-pickup tour visits required depots to satisfy demand then drops
        // Identify participating depots:
        List<Depot> participatingDepots = new ArrayList<>();
        if (requestedStartDepotId != null) {
            activeDepots.stream()
                    .filter(d -> d.getDepotId().equals(requestedStartDepotId))
                    .findFirst()
                    .ifPresent(participatingDepots::add);
        }
        for (Depot d : activeDepots) {
            if (participatingDepots.stream().noneMatch(pd -> pd.getDepotId().equals(d.getDepotId()))) {
                participatingDepots.add(d);
            }
        }

        if (participatingDepots.size() < 2) {
            return null; // Equivalent to Candidate A
        }

        // Sort participating depots by proximity to demand destination zones (closer depots allocate first)
        List<Zone> destinationZones = requestsByZoneId.values().stream()
                .map(list -> list.get(0).getZone())
                .distinct()
                .toList();

        participatingDepots.sort(Comparator.comparingDouble(d -> {
            return destinationZones.stream()
                    .mapToDouble(z -> {
                        var res = roadNetworkService.findShortestPath(d.getDepotName(), z.getZoneName());
                        return res.reachable() ? res.totalDistanceKm() : 999.0;
                    })
                    .average().orElse(999.0);
        }));

        String name = "Candidate C (Multi-Pickup Tour)";
        List<String> depotNames = participatingDepots.stream().map(Depot::getDepotName).toList();
        DeliveryPlanCandidateDTO dto = new DeliveryPlanCandidateDTO(
                "MULTI_PICKUP_TOUR",
                name,
                depotNames,
                null,
                0.0,
                0.0,
                1,
                true,
                null
        );

        // 1. Vehicle free check
        // 2. Vehicle capacity check
        List<DeliveryVehicle> vehiclePool = !availableVehicles.isEmpty() ? availableVehicles : allVehicles;
        if (!vehiclePool.isEmpty()) {
            boolean fits = vehiclePool.stream().anyMatch(v ->
                    totalCargoLoad.getTotalWeightKg() <= v.getMaxCargoWeightKg() &&
                    totalCargoLoad.getTotalVolumeM3() <= v.getMaxCargoVolumeM3()
            );
            if (!fits) {
                double maxWeight = vehiclePool.stream().mapToDouble(DeliveryVehicle::getMaxCargoWeightKg).max().orElse(0.0);
                dto.setFeasible(false);
                dto.setRejectionReason(String.format("Cargo weight (%.1f kg) exceeds single vehicle capacity (%.1f kg)",
                        totalCargoLoad.getTotalWeightKg(), maxWeight));
                return new EvaluatedCandidateInternal(dto, null);
            }
        }

        // 3. Tour Ordering: Depot pickups visited first, then drops in optimal sequence
        Depot primaryDepot = participatingDepots.get(0);
        List<Depot> secondaryDepots = participatingDepots.subList(1, participatingDepots.size());

        List<String> itinerary = new ArrayList<>();
        itinerary.add(primaryDepot.getDepotName());

        String curr = primaryDepot.getDepotName();
        double totalDist = 0.0;
        double totalTime = 0.0;

        for (Depot sec : secondaryDepots) {
            RoadNetworkService.PathResult leg = roadNetworkService.findShortestPath(curr, sec.getDepotName());
            if (!leg.reachable()) {
                dto.setFeasible(false);
                dto.setRejectionReason("Pickup depot unreachable: " + leg.errorMessage());
                return new EvaluatedCandidateInternal(dto, null);
            }
            totalDist += leg.totalDistanceKm();
            totalTime += leg.totalTravelTimeMinutes();
            itinerary.add(sec.getDepotName());
            curr = sec.getDepotName();
        }

        List<Zone> zones = requestsByZoneId.values().stream()
                .map(list -> list.get(0).getZone())
                .toList();
        List<Zone> optimalDrops = optimizeZoneSequence(curr, zones);

        for (Zone z : optimalDrops) {
            RoadNetworkService.PathResult leg = roadNetworkService.findShortestPath(curr, z.getZoneName());
            if (!leg.reachable()) {
                dto.setFeasible(false);
                dto.setRejectionReason("Delivery stop unreachable: " + leg.errorMessage());
                return new EvaluatedCandidateInternal(dto, null);
            }
            totalDist += leg.totalDistanceKm();
            totalTime += leg.totalTravelTimeMinutes();
            itinerary.add(z.getZoneName());
            curr = z.getZoneName();
        }

        dto.setTotalDistanceKm(Math.round(totalDist * 10.0) / 10.0);
        dto.setTotalTravelTimeMinutes(Math.round(totalTime * 10.0) / 10.0);
        dto.setRouteSummary(String.join(" -> ", itinerary) + String.format(" (%.1f km, ~%.0f mins)", totalDist, totalTime));

        // Build stops & allocations with multi-depot stock sourcing
        List<OrderedStopDef> stops = new ArrayList<>();
        int seq = 1;
        Map<String, Double> depotAllocs = new LinkedHashMap<>();

        // Track allocated stock per item type across participating depots
        Map<SupplyItemType, Double> allocatedPerItem = new HashMap<>();

        for (Map.Entry<SupplyItemType, Double> entry : totalDemands.entrySet()) {
            SupplyItemType itemType = entry.getKey();
            double needed = entry.getValue();

            for (Depot d : participatingDepots) {
                if (needed <= 0.0) break;
                double avail = depotInventoryRepository.findByDepotDepotIdAndSupplyItemType(d.getDepotId(), itemType)
                        .map(DepotInventory::getAvailableQuantity).orElse(0.0);
                if (avail > 0.0) {
                    double take = Math.min(avail, needed);
                    depotAllocs.merge(d.getDepotId() + ":" + itemType.name(), take, Double::sum);
                    allocatedPerItem.merge(itemType, take, Double::sum);
                    needed -= take;
                }
            }
        }

        for (Zone z : optimalDrops) {
            List<EmergencyRequest> zReqs = requestsByZoneId.get(z.getZoneId());
            List<StopItemAllocationDef> allocs = new ArrayList<>();
            for (EmergencyRequest req : zReqs) {
                SupplyItemType it = supplyRequestGateway.getSupplyItemType(req);
                double dem = supplyRequestIntakeService.getRemainingDemand(req.getRequestId());
                double availForReq = allocatedPerItem.getOrDefault(it, 0.0);
                double allocatedQty = Math.min(dem, availForReq);
                allocatedPerItem.put(it, Math.max(0.0, availForReq - allocatedQty));

                allocs.add(new StopItemAllocationDef(req.getRequestId(), it, dem, allocatedQty, it.getDefaultUnit(), primaryDepot.getDepotId()));
            }
            stops.add(new OrderedStopDef(seq++, z, allocs));
        }

        CandidatePlanBlueprint blueprint = new CandidatePlanBlueprint(
                dto, primaryDepot, stops, depotAllocs, Collections.emptyList()
        );

        return new EvaluatedCandidateInternal(dto, blueprint);
    }

    // -------------------------------------------------------------------------
    // Helper: Find Optimal Sequence of Zones (Permutation if <= 6, else NN)
    // -------------------------------------------------------------------------
    private List<Zone> optimizeZoneSequence(String startLocation, List<Zone> zones) {
        if (zones.size() <= 1) {
            return new ArrayList<>(zones);
        }

        // Exhaustive permutation search for <= 6 zones guarantees global shortest travel time
        if (zones.size() <= 6) {
            List<List<Zone>> perms = generateZonePermutations(zones);
            List<Zone> bestPerm = null;
            double bestDist = Double.POSITIVE_INFINITY;
            double bestTime = Double.POSITIVE_INFINITY;

            for (List<Zone> perm : perms) {
                double d = 0.0;
                double t = 0.0;
                boolean valid = true;
                String prev = startLocation;

                for (Zone z : perm) {
                    RoadNetworkService.PathResult leg = roadNetworkService.findShortestPath(prev, z.getZoneName());
                    if (!leg.reachable()) {
                        valid = false;
                        break;
                    }
                    d += leg.totalDistanceKm();
                    t += leg.totalTravelTimeMinutes();
                    prev = z.getZoneName();
                }

                if (valid) {
                    if (d < bestDist || (Double.compare(d, bestDist) == 0 && t < bestTime)) {
                        bestDist = d;
                        bestTime = t;
                        bestPerm = perm;
                    }
                }
            }

            if (bestPerm != null) {
                return bestPerm;
            }
        }

        // Greedy Nearest-Neighbour Heuristic
        List<Zone> remaining = new ArrayList<>(zones);
        List<Zone> result = new ArrayList<>();
        String curr = startLocation;

        while (!remaining.isEmpty()) {
            Zone nearest = null;
            double minDist = Double.POSITIVE_INFINITY;

            for (Zone cand : remaining) {
                RoadNetworkService.PathResult leg = roadNetworkService.findShortestPath(curr, cand.getZoneName());
                if (leg.reachable() && leg.totalDistanceKm() < minDist) {
                    minDist = leg.totalDistanceKm();
                    nearest = cand;
                }
            }

            if (nearest == null) {
                result.addAll(remaining);
                break;
            }

            result.add(nearest);
            curr = nearest.getZoneName();
            final Zone finalNearest = nearest;
            remaining.removeIf(z -> Objects.equals(z.getZoneId(), finalNearest.getZoneId()));
        }

        return result;
    }

    private List<List<Zone>> generateZonePermutations(List<Zone> list) {
        List<List<Zone>> result = new ArrayList<>();
        permuteZoneHelper(new ArrayList<>(list), 0, result);
        return result;
    }

    private void permuteZoneHelper(List<Zone> arr, int k, List<List<Zone>> result) {
        if (k == arr.size()) {
            result.add(new ArrayList<>(arr));
            return;
        }
        for (int i = k; i < arr.size(); i++) {
            Collections.swap(arr, i, k);
            permuteZoneHelper(arr, k + 1, result);
            Collections.swap(arr, k, i);
        }
    }

    private record EvaluatedCandidateInternal(
            DeliveryPlanCandidateDTO dto,
            CandidatePlanBlueprint blueprint
    ) {}
}

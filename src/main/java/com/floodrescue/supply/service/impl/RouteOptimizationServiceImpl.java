package com.floodrescue.supply.service.impl;

import com.floodrescue.model.Zone;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryStop;
import com.floodrescue.supply.domain.model.DeliveryStopAllocation;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.PlanDepotAllocation;
import com.floodrescue.supply.dto.OptimizedRouteDTO;
import com.floodrescue.supply.dto.RouteStopDTO;
import com.floodrescue.supply.repository.DeliveryPlanRepository;
import com.floodrescue.supply.repository.DeliveryStopAllocationRepository;
import com.floodrescue.supply.repository.DeliveryStopRepository;
import com.floodrescue.supply.repository.PlanDepotAllocationRepository;
import com.floodrescue.supply.service.RoadNetworkService;
import com.floodrescue.supply.service.RouteOptimizationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementation of RouteOptimizationService using Dijkstra point-to-point road segments
 * and deterministic permutation search for multi-stop delivery sequencing.
 */
@Service
@Transactional(readOnly = true)
public class RouteOptimizationServiceImpl implements RouteOptimizationService {

    private static final Logger log = LoggerFactory.getLogger(RouteOptimizationServiceImpl.class);

    private final DeliveryPlanRepository deliveryPlanRepository;
    private final RoadNetworkService roadNetworkService;
    private final DeliveryStopRepository deliveryStopRepository;
    private final PlanDepotAllocationRepository planDepotAllocationRepository;
    private final DeliveryStopAllocationRepository deliveryStopAllocationRepository;

    public RouteOptimizationServiceImpl(DeliveryPlanRepository deliveryPlanRepository,
                                        RoadNetworkService roadNetworkService,
                                        DeliveryStopRepository deliveryStopRepository,
                                        PlanDepotAllocationRepository planDepotAllocationRepository,
                                        DeliveryStopAllocationRepository deliveryStopAllocationRepository) {
        this.deliveryPlanRepository = deliveryPlanRepository;
        this.roadNetworkService = roadNetworkService;
        this.deliveryStopRepository = deliveryStopRepository;
        this.planDepotAllocationRepository = planDepotAllocationRepository;
        this.deliveryStopAllocationRepository = deliveryStopAllocationRepository;
    }

    @Override
    public OptimizedRouteDTO optimizeRoute(Long planId) {
        if (planId == null) {
            throw new IllegalArgumentException("Plan ID cannot be null");
        }
        DeliveryPlan plan = deliveryPlanRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery plan not found with ID: " + planId));
        return optimizeRoute(plan);
    }

    @Override
    public OptimizedRouteDTO optimizeRoute(DeliveryPlan plan) {
        if (plan == null) {
            throw new IllegalArgumentException("Delivery plan cannot be null");
        }

        List<String> warnings = new ArrayList<>();
        warnings.add("DEMO SIMULATION: All route distances and travel durations are simulated land road models.");

        List<DeliveryStop> stops = (plan.getPlanId() != null)
                ? deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(plan.getPlanId())
                : (plan.getStops() != null ? plan.getStops() : Collections.emptyList());

        List<PlanDepotAllocation> depotAllocs = (plan.getPlanId() != null)
                ? planDepotAllocationRepository.findByDeliveryPlanPlanId(plan.getPlanId())
                : (plan.getDepotAllocations() != null ? plan.getDepotAllocations() : Collections.emptyList());

        if (stops.isEmpty()) {
            return new OptimizedRouteDTO(plan.getPlanId(), "No delivery stops planned",
                    0.0, 0.0, true, null, Collections.emptyList(), warnings);
        }

        // 1. Identify and register source depot and pickup depots
        Depot primaryDepot = plan.getSourceDepot();
        List<Depot> pickupDepots = new ArrayList<>();

        for (PlanDepotAllocation pda : depotAllocs) {
            if (pda.getDepot() != null && pickupDepots.stream().noneMatch(d -> Objects.equals(d.getDepotId(), pda.getDepot().getDepotId()))) {
                pickupDepots.add(pda.getDepot());
            }
        }

        if (primaryDepot == null && !pickupDepots.isEmpty()) {
            primaryDepot = pickupDepots.get(0);
        }

        // Fallback default depot location if none assigned
        String sourceLocationName = primaryDepot != null ? primaryDepot.getDepotName() : "Central Logistics Hub";
        String sourceZoneName = (primaryDepot != null && primaryDepot.getZone() != null)
                ? primaryDepot.getZone().getZoneName() : "Zone A";

        roadNetworkService.registerLocationIfAbsent(sourceLocationName, sourceZoneName);

        // Register any other secondary pickup depots
        List<Depot> secondaryDepots = new ArrayList<>();
        for (Depot d : pickupDepots) {
            if (primaryDepot == null || !Objects.equals(d.getDepotId(), primaryDepot.getDepotId())) {
                secondaryDepots.add(d);
                String zoneName = d.getZone() != null ? d.getZone().getZoneName() : "Zone A";
                roadNetworkService.registerLocationIfAbsent(d.getDepotName(), zoneName);
            }
        }

        // 2. Identify delivery stops (Zones)
        List<DeliveryStop> deliveryStops = new ArrayList<>(stops);
        for (DeliveryStop stop : deliveryStops) {
            Zone z = stop.getZone();
            if (z != null) {
                roadNetworkService.registerLocationIfAbsent(z.getZoneName(), z.getZoneName());
            }
        }

        // 3. Determine optimal delivery drop order
        // Secondary depots visited first in nearest-neighbour order from source depot
        List<String> pickupStopNames = new ArrayList<>();
        pickupStopNames.add(sourceLocationName);

        String currentLoc = sourceLocationName;
        List<Depot> remainingSecondary = new ArrayList<>(secondaryDepots);

        while (!remainingSecondary.isEmpty()) {
            Depot closest = null;
            double minTime = Double.POSITIVE_INFINITY;

            for (Depot candidate : remainingSecondary) {
                RoadNetworkService.PathResult pr = roadNetworkService.findShortestPath(currentLoc, candidate.getDepotName());
                if (pr.reachable() && pr.totalTravelTimeMinutes() < minTime) {
                    minTime = pr.totalTravelTimeMinutes();
                    closest = candidate;
                }
            }

            if (closest == null) {
                // Secondary depot unreachable
                String unreachableName = remainingSecondary.get(0).getDepotName();
                return new OptimizedRouteDTO(plan.getPlanId(), "Route blocked", 0.0, 0.0, false,
                        "Secondary pickup depot '" + unreachableName + "' is unreachable from '" + currentLoc + "'",
                        Collections.emptyList(), warnings);
            }

            pickupStopNames.add(closest.getDepotName());
            currentLoc = closest.getDepotName();
            final Depot finalClosest = closest;
            remainingSecondary.removeIf(d -> Objects.equals(d.getDepotId(), finalClosest.getDepotId()) ||
                    Objects.equals(d.getDepotName(), finalClosest.getDepotName()));
        }

        // Find optimal permutation of delivery zone stops starting from the last pickup location
        List<DeliveryStop> optimalDropStops = findOptimalDropSequence(currentLoc, deliveryStops);

        // 4. Construct complete turn-by-turn itinerary
        List<RouteStopDTO> orderedStops = new ArrayList<>();
        double cumulativeDistance = 0.0;
        double cumulativeTime = 0.0;
        int sequenceNum = 1;

        // Stop 1: Source Depot
        String initialAction = buildDepotActionSummary(primaryDepot, depotAllocs, true);
        orderedStops.add(new RouteStopDTO(
                sequenceNum++,
                sourceLocationName,
                sourceLocationName,
                "SOURCE_DEPOT",
                primaryDepot != null && primaryDepot.getZone() != null ? primaryDepot.getZone().getZoneId() : null,
                primaryDepot != null ? primaryDepot.getDepotId() : null,
                0.0,
                0.0,
                0.0,
                0.0,
                "Origin: " + sourceLocationName,
                initialAction
        ));

        String previousLocation = sourceLocationName;

        // Subsequent Pickup Depots
        for (int i = 1; i < pickupStopNames.size(); i++) {
            String depotName = pickupStopNames.get(i);
            Depot secondaryDepot = secondaryDepots.stream()
                    .filter(d -> d.getDepotName().equals(depotName))
                    .findFirst().orElse(null);

            RoadNetworkService.PathResult legPath = roadNetworkService.findShortestPath(previousLocation, depotName);
            if (!legPath.reachable()) {
                return new OptimizedRouteDTO(plan.getPlanId(), "Route blocked", 0.0, 0.0, false,
                        legPath.errorMessage(), Collections.emptyList(), warnings);
            }

            cumulativeDistance += legPath.totalDistanceKm();
            cumulativeTime += legPath.totalTravelTimeMinutes();

            String action = buildDepotActionSummary(secondaryDepot, depotAllocs, false);
            orderedStops.add(new RouteStopDTO(
                    sequenceNum++,
                    depotName,
                    depotName,
                    "DEPOT_PICKUP",
                    secondaryDepot != null && secondaryDepot.getZone() != null ? secondaryDepot.getZone().getZoneId() : null,
                    secondaryDepot != null ? secondaryDepot.getDepotId() : null,
                    legPath.totalDistanceKm(),
                    legPath.totalTravelTimeMinutes(),
                    cumulativeDistance,
                    cumulativeTime,
                    String.join(" -> ", legPath.roadSegments()),
                    action
            ));

            previousLocation = depotName;
        }

        // Delivery Drop Stops
        for (DeliveryStop stop : optimalDropStops) {
            String zoneName = stop.getZone() != null ? stop.getZone().getZoneName() : "Zone (Unspecified)";
            RoadNetworkService.PathResult legPath = roadNetworkService.findShortestPath(previousLocation, zoneName);

            if (!legPath.reachable()) {
                return new OptimizedRouteDTO(plan.getPlanId(), "Route blocked", 0.0, 0.0, false,
                        legPath.errorMessage(), Collections.emptyList(), warnings);
            }

            cumulativeDistance += legPath.totalDistanceKm();
            cumulativeTime += legPath.totalTravelTimeMinutes();

            String dropAction = buildDropActionSummary(stop);
            orderedStops.add(new RouteStopDTO(
                    sequenceNum++,
                    zoneName,
                    zoneName,
                    "ZONE_DELIVERY",
                    stop.getZone() != null ? stop.getZone().getZoneId() : null,
                    null,
                    legPath.totalDistanceKm(),
                    legPath.totalTravelTimeMinutes(),
                    cumulativeDistance,
                    cumulativeTime,
                    String.join(" -> ", legPath.roadSegments()),
                    dropAction
            ));

            previousLocation = zoneName;
        }

        // Summary representation
        List<String> names = orderedStops.stream().map(RouteStopDTO::getLocationName).toList();
        String summary = String.join(" -> ", names) + " (" +
                String.format("%.1f", cumulativeDistance) + " km, ~" +
                Math.round(cumulativeTime) + " mins)";

        return new OptimizedRouteDTO(
                plan.getPlanId(),
                summary,
                Math.round(cumulativeDistance * 10.0) / 10.0,
                Math.round(cumulativeTime * 10.0) / 10.0,
                true,
                null,
                orderedStops,
                warnings
        );
    }

    private List<DeliveryStop> findOptimalDropSequence(String startLocation, List<DeliveryStop> stops) {
        if (stops.size() <= 1) {
            return stops;
        }

        // For small N (<= 6 stops), exhaustive permutation search guarantees global optimal travel time
        if (stops.size() <= 6) {
            List<List<DeliveryStop>> permutations = generatePermutations(stops);
            List<DeliveryStop> bestPermutation = null;
            double bestTime = Double.POSITIVE_INFINITY;
            double bestDistance = Double.POSITIVE_INFINITY;

            for (List<DeliveryStop> perm : permutations) {
                double time = 0.0;
                double dist = 0.0;
                boolean valid = true;
                String prev = startLocation;

                for (DeliveryStop s : perm) {
                    String zName = s.getZone() != null ? s.getZone().getZoneName() : "Zone A";
                    RoadNetworkService.PathResult res = roadNetworkService.findShortestPath(prev, zName);
                    if (!res.reachable()) {
                        valid = false;
                        break;
                    }
                    time += res.totalTravelTimeMinutes();
                    dist += res.totalDistanceKm();
                    prev = zName;
                }

                if (valid) {
                    if (time < bestTime || (Double.compare(time, bestTime) == 0 && dist < bestDistance)) {
                        bestTime = time;
                        bestDistance = dist;
                        bestPermutation = perm;
                    }
                }
            }

            if (bestPermutation != null) {
                return bestPermutation;
            }
        }

        // Fallback greedy nearest-neighbour heuristic
        List<DeliveryStop> remaining = new ArrayList<>(stops);
        List<DeliveryStop> ordered = new ArrayList<>();
        String curr = startLocation;

        while (!remaining.isEmpty()) {
            DeliveryStop nearest = null;
            double minTime = Double.POSITIVE_INFINITY;

            for (DeliveryStop s : remaining) {
                String zName = s.getZone() != null ? s.getZone().getZoneName() : "Zone A";
                RoadNetworkService.PathResult res = roadNetworkService.findShortestPath(curr, zName);
                if (res.reachable() && res.totalTravelTimeMinutes() < minTime) {
                    minTime = res.totalTravelTimeMinutes();
                    nearest = s;
                }
            }

            if (nearest == null) {
                ordered.addAll(remaining);
                break;
            }

            ordered.add(nearest);
            curr = nearest.getZone() != null ? nearest.getZone().getZoneName() : "Zone A";
            final DeliveryStop finalNearest = nearest;
            remaining.removeIf(s -> (s.getStopId() != null && Objects.equals(s.getStopId(), finalNearest.getStopId()))
                    || (s.getStopSequence() == finalNearest.getStopSequence()));
        }

        return ordered;
    }

    private List<List<DeliveryStop>> generatePermutations(List<DeliveryStop> original) {
        List<List<DeliveryStop>> result = new ArrayList<>();
        permuteHelper(original, 0, result);
        return result;
    }

    private void permuteHelper(List<DeliveryStop> arr, int k, List<List<DeliveryStop>> result) {
        for (int i = k; i < arr.size(); i++) {
            Collections.swap(arr, i, k);
            permuteHelper(arr, k + 1, result);
            Collections.swap(arr, k, i);
        }
        if (k == arr.size() - 1) {
            result.add(new ArrayList<>(arr));
        }
    }

    private String buildDepotActionSummary(Depot depot, List<PlanDepotAllocation> depotAllocs, boolean isSource) {
        if (depot == null) return "Load planned relief supplies";

        List<PlanDepotAllocation> allocations = (depotAllocs != null ? depotAllocs : Collections.<PlanDepotAllocation>emptyList()).stream()
                .filter(pda -> pda.getDepot() != null && depot.getDepotId().equals(pda.getDepot().getDepotId()))
                .toList();

        if (allocations.isEmpty()) {
            return isSource ? "Depart origin depot" : "Pickup supplies";
        }

        return "Pickup: " + allocations.stream()
                .map(a -> String.format("%.1f %s %s", a.getAllocatedQuantity(), a.getUnit(), a.getSupplyItemType()))
                .collect(Collectors.joining(", "));
    }

    private String buildDropActionSummary(DeliveryStop stop) {
        if (stop == null) {
            return "Arrive at delivery stop";
        }

        List<DeliveryStopAllocation> allocations = (stop.getStopId() != null)
                ? deliveryStopAllocationRepository.findByDeliveryStopStopId(stop.getStopId())
                : (stop.getAllocations() != null ? stop.getAllocations() : Collections.emptyList());

        if (allocations.isEmpty()) {
            return "Arrive at delivery stop";
        }

        return "Deliver: " + allocations.stream()
                .map(a -> String.format("%.1f %s %s", a.getAllocatedQuantity(), a.getUnit(), a.getSupplyItemType()))
                .collect(Collectors.joining(", "));
    }
}

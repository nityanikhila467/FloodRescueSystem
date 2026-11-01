package com.floodrescue.supply.service;

import com.floodrescue.supply.dto.RoadNetworkDTO;

import java.util.Collections;
import java.util.List;

/**
 * Service interface governing Person 3's simulated overland road network and point-to-point Dijkstra routing.
 */
public interface RoadNetworkService {

    /**
     * Value object representing the outcome of a point-to-point shortest road path computation.
     */
    record PathResult(boolean reachable,
                      List<String> nodeSequence,
                      List<String> roadSegments,
                      double totalDistanceKm,
                      double totalTravelTimeMinutes,
                      String errorMessage) {

        public static PathResult unreachable(String from, String to, String reason) {
            return new PathResult(false, Collections.emptyList(), Collections.emptyList(),
                    0.0, 0.0, "No overland road route exists between '" + from + "' and '" + to + "': " + reason);
        }

        public static PathResult singleNode(String node) {
            return new PathResult(true, List.of(node), Collections.emptyList(), 0.0, 0.0, null);
        }
    }

    /**
     * Retrieves the current topological state of the simulated road network.
     */
    RoadNetworkDTO getRoadNetwork();

    /**
     * Dynamically blocks a bidirectional road segment due to flood water, debris, or hazard.
     */
    void blockRoad(String fromNode, String toNode, String reason);

    /**
     * Unblocks a previously blocked road segment.
     */
    void unblockRoad(String fromNode, String toNode);

    /**
     * Resets all road network edges to their default unblocked simulation values.
     */
    void resetRoadNetwork();

    /**
     * Checks if a road segment between two locations is currently blocked.
     */
    boolean isEdgeBlocked(String fromNode, String toNode);

    /**
     * Finds the shortest overland road path between two locations using Dijkstra's algorithm.
     */
    PathResult findShortestPath(String startLocation, String targetLocation);

    /**
     * Dynamically registers a depot or zone node and connects it to the road graph if not present.
     */
    void registerLocationIfAbsent(String locationName, String connectedZoneName);
}


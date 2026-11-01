package com.floodrescue.rescue.optimization;

import com.floodrescue.rescue.domain.value.RouteSummary;

import java.util.Set;

/**
 * Interface abstracting water route planning and travel cost estimation.
 */
public interface RoutePlanner {

    /**
     * Calculates the shortest navigable water route between an origin zone and destination shelter.
     *
     * @param originZoneId         source flood zone ID
     * @param destinationShelterId destination shelter ID
     * @param blockedEdges         set of edge identifiers known to be blocked or hazardous
     * @return RouteSummary describing waypoints, distance (km), and estimated travel time (min)
     */
    RouteSummary calculateRoute(int originZoneId, String destinationShelterId, Set<String> blockedEdges);

    /**
     * Calculates the complete operational route: start node (depot) -> flood zone -> shelter.
     *
     * @param startNode            departure node (depot name or node ID)
     * @param originZoneId         source flood zone ID where victims are located
     * @param destinationShelterId destination safe shelter ID
     * @param blockedEdges         set of edge identifiers known to be blocked or hazardous
     * @return RouteSummary describing waypoints from start node through zone to shelter
     */
    default RouteSummary calculateRoute(String startNode, int originZoneId, String destinationShelterId, Set<String> blockedEdges) {
        return calculateRoute(originZoneId, destinationShelterId, blockedEdges);
    }
}


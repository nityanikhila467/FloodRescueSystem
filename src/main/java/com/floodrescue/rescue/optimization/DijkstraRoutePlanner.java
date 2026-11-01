package com.floodrescue.rescue.optimization;

import com.floodrescue.rescue.domain.value.RouteSummary;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Real Dijkstra shortest-path water routing engine.
 * Computes optimal navigable water paths across flood zones, staging bases, and shelters.
 * Enforces safety: blocked or hazardous waterway edges are completely excluded.
 */
@Component
public class DijkstraRoutePlanner implements RoutePlanner {

    public static class Edge {
        private final String targetNode;
        private final String edgeId;
        private final double distanceKm;
        private final double travelTimeMinutes;

        public Edge(String targetNode, String edgeId, double distanceKm, double travelTimeMinutes) {
            this.targetNode = targetNode;
            this.edgeId = edgeId;
            this.distanceKm = distanceKm;
            this.travelTimeMinutes = travelTimeMinutes;
        }

        public String getTargetNode() {
            return targetNode;
        }

        public String getEdgeId() {
            return edgeId;
        }

        public double getDistanceKm() {
            return distanceKm;
        }

        public double getTravelTimeMinutes() {
            return travelTimeMinutes;
        }
    }

    private static class NodeDistance {
        private final String node;
        private final double distance;

        public NodeDistance(String node, double distance) {
            this.node = node;
            this.distance = distance;
        }
    }

    // Graph adjacency list: NodeId -> List<Edge>
    private final Map<String, List<Edge>> adjacencyList = new HashMap<>();

    public DijkstraRoutePlanner() {
        initializeTopology();
    }

    private void initializeTopology() {
        // Nodes:
        // Zones: ZONE_1 (Zone A), ZONE_2 (Zone B), ZONE_3 (Zone C), ZONE_4 (Zone D)
        // Staging: HQ_STAGING
        // Shelters: SHELTER-1, SHELTER-2, SHELTER-3, SHELTER-4
        // Depots: Depot 1 (Zone A), Depot 2 (Zone D)

        // Depot connectors (Mission start nodes)
        addEdge("DEPOT_1", "ZONE_1", "DEP1-Z1", 1.5, 5.0);
        addEdge("Depot 1", "ZONE_1", "DEP1-Z1", 1.5, 5.0);
        addEdge("DEPOT_2", "ZONE_4", "DEP2-Z4", 1.8, 6.0);
        addEdge("Depot 2", "ZONE_4", "DEP2-Z4", 1.8, 6.0);

        // Waterway network connections (bidirectional waterways)
        addEdge("HQ_STAGING", "ZONE_1", "HQ-Z1", 4.0, 12.0);
        addEdge("HQ_STAGING", "ZONE_2", "HQ-Z2", 6.5, 18.0);
        addEdge("ZONE_1", "ZONE_2", "Z1-Z2", 3.2, 10.0);
        addEdge("ZONE_1", "ZONE_3", "Z1-Z3", 5.0, 15.0);
        addEdge("ZONE_2", "ZONE_4", "Z2-Z4", 4.5, 14.0);
        addEdge("ZONE_3", "ZONE_4", "Z3-Z4", 7.0, 22.0);

        // Shelter connectors
        addEdge("ZONE_1", "SHELTER-1", "Z1-SH1", 2.0, 6.0);
        addEdge("ZONE_2", "SHELTER-1", "Z2-SH1", 3.8, 11.0);
        addEdge("ZONE_2", "SHELTER-2", "Z2-SH2", 2.5, 8.0);
        addEdge("ZONE_3", "SHELTER-2", "Z3-SH2", 4.0, 12.0);
        addEdge("ZONE_4", "SHELTER-3", "Z4-SH3", 3.0, 9.0);
        addEdge("ZONE_3", "SHELTER-3", "Z3-SH3", 5.5, 16.0);
        addEdge("ZONE_3", "SHELTER-4", "Z3-SH4", 2.8, 8.0);
        addEdge("ZONE_4", "SHELTER-4", "Z4-SH4", 4.2, 12.0);
        addEdge("ZONE_2", "SHELTER-4", "Z2-SH4", 5.0, 15.0);
    }

    private void addEdge(String u, String v, String edgeId, double distKm, double timeMin) {
        adjacencyList.computeIfAbsent(u, k -> new ArrayList<>()).add(new Edge(v, edgeId, distKm, timeMin));
        adjacencyList.computeIfAbsent(v, k -> new ArrayList<>()).add(new Edge(u, edgeId, distKm, timeMin));
    }

    @Override
    public RouteSummary calculateRoute(int originZoneId, String destinationShelterId, Set<String> blockedEdges) {
        String originNode = "ZONE_" + originZoneId;
        String destNode = destinationShelterId != null ? destinationShelterId.trim().toUpperCase() : "SHELTER-1";
        Set<String> blocked = blockedEdges != null ? blockedEdges : Collections.emptySet();
        return runDijkstra(originNode, destNode, blocked);
    }

    @Override
    public RouteSummary calculateRoute(String startNode, int originZoneId, String destinationShelterId, Set<String> blockedEdges) {
        String zoneNode = "ZONE_" + originZoneId;
        String destNode = destinationShelterId != null ? destinationShelterId.trim().toUpperCase() : "SHELTER-1";
        Set<String> blocked = blockedEdges != null ? blockedEdges : Collections.emptySet();

        if (startNode == null || startNode.trim().isEmpty() || startNode.trim().equalsIgnoreCase(zoneNode)) {
            return calculateRoute(originZoneId, destinationShelterId, blockedEdges);
        }

        String start = normalizeDepotNode(startNode.trim());
        if (!adjacencyList.containsKey(start)) {
            addEdge(start, zoneNode, "DEP-" + start + "-Z" + originZoneId, 1.5, 5.0);
        }

        RouteSummary leg1 = runDijkstra(start, zoneNode, blocked);
        if (leg1.isBlocked()) {
            return RouteSummary.blocked(startNode, destNode, "No route from start node '" + startNode + "' to zone " + zoneNode);
        }

        RouteSummary leg2 = runDijkstra(zoneNode, destNode, blocked);
        if (leg2.isBlocked()) {
            return RouteSummary.blocked(startNode, destNode, "No route from zone " + zoneNode + " to shelter " + destNode);
        }

        List<String> combinedWaypoints = new ArrayList<>(leg1.getWaypoints());
        if (!combinedWaypoints.isEmpty() && !leg2.getWaypoints().isEmpty() &&
                combinedWaypoints.get(combinedWaypoints.size() - 1).equalsIgnoreCase(leg2.getWaypoints().get(0))) {
            combinedWaypoints.addAll(leg2.getWaypoints().subList(1, leg2.getWaypoints().size()));
        } else {
            combinedWaypoints.addAll(leg2.getWaypoints());
        }

        double totalDist = leg1.getDistanceKm() + leg2.getDistanceKm();
        double totalTime = leg1.getEstimatedTravelTimeMinutes() + leg2.getEstimatedTravelTimeMinutes();

        return new RouteSummary(startNode.trim(), destNode, totalDist, totalTime, combinedWaypoints, false, null);
    }

    private String normalizeDepotNode(String name) {
        if (name == null) return "DEPOT_1";
        String n = name.trim();
        if (n.equalsIgnoreCase("Depot 1") || n.equalsIgnoreCase("DEPOT_1") || n.equalsIgnoreCase("DEPOT-1")) {
            return "Depot 1";
        }
        if (n.equalsIgnoreCase("Depot 2") || n.equalsIgnoreCase("DEPOT_2") || n.equalsIgnoreCase("DEPOT-2")) {
            return "Depot 2";
        }
        return n;
    }

    private RouteSummary runDijkstra(String originNode, String destNode, Set<String> blocked) {
        if (!adjacencyList.containsKey(originNode)) {
            return RouteSummary.blocked(originNode, destNode, "Origin node not found in waterway graph: " + originNode);
        }
        if (!adjacencyList.containsKey(destNode)) {
            return RouteSummary.blocked(originNode, destNode, "Destination node not found in waterway graph: " + destNode);
        }

        // Dijkstra's Algorithm
        Map<String, Double> distances = new HashMap<>();
        Map<String, Double> travelTimes = new HashMap<>();
        Map<String, String> predecessors = new HashMap<>();
        Set<String> visited = new HashSet<>();

        for (String node : adjacencyList.keySet()) {
            distances.put(node, Double.POSITIVE_INFINITY);
            travelTimes.put(node, Double.POSITIVE_INFINITY);
        }

        distances.put(originNode, 0.0);
        travelTimes.put(originNode, 0.0);

        PriorityQueue<NodeDistance> pq = new PriorityQueue<>(Comparator.comparingDouble(nd -> nd.distance));
        pq.add(new NodeDistance(originNode, 0.0));

        while (!pq.isEmpty()) {
            NodeDistance current = pq.poll();
            String u = current.node;

            if (visited.contains(u)) continue;
            visited.add(u);

            if (u.equals(destNode)) break;

            for (Edge edge : adjacencyList.getOrDefault(u, Collections.emptyList())) {
                String v = edge.getTargetNode();
                if (visited.contains(v)) continue;

                // Safety constraint: completely exclude blocked channels
                if (blocked != null && blocked.contains(edge.getEdgeId())) continue;

                double newDist = distances.get(u) + edge.getDistanceKm();
                if (newDist < distances.get(v)) {
                    distances.put(v, newDist);
                    travelTimes.put(v, travelTimes.get(u) + edge.getTravelTimeMinutes());
                    predecessors.put(v, u);
                    pq.add(new NodeDistance(v, newDist));
                }
            }
        }

        double totalDist = distances.get(destNode);
        if (Double.isInfinite(totalDist)) {
            return RouteSummary.blocked(originNode, destNode, "No navigable waterway corridor exists (all routes blocked or inaccessible)");
        }

        // Reconstruct path
        List<String> path = new ArrayList<>();
        String curr = destNode;
        while (curr != null) {
            path.add(curr);
            curr = predecessors.get(curr);
        }
        Collections.reverse(path);

        double totalTime = travelTimes.get(destNode);
        return new RouteSummary(originNode, destNode, totalDist, totalTime, path, false, null);
    }
}


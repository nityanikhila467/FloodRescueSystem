package com.floodrescue.supply.service.impl;

import com.floodrescue.supply.dto.RoadEdgeDTO;
import com.floodrescue.supply.dto.RoadNetworkDTO;
import com.floodrescue.supply.service.RoadNetworkService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementation of Person 3's Simulated Overland Road Network and Dijkstra Shortest Path Planner.
 * Operates independently from Person 2's waterway routing model.
 */
@Service
public class RoadNetworkServiceImpl implements RoadNetworkService {

    private static final Logger log = LoggerFactory.getLogger(RoadNetworkServiceImpl.class);

    public static class InternalRoadEdge {
        private final String fromNode;
        private final String toNode;
        private final String roadName;
        private final double distanceKm;
        private final double travelTimeMinutes;
        private volatile boolean blocked;
        private volatile String blockReason;

        public InternalRoadEdge(String fromNode, String toNode, String roadName,
                                double distanceKm, double travelTimeMinutes) {
            this.fromNode = fromNode;
            this.toNode = toNode;
            this.roadName = roadName;
            this.distanceKm = distanceKm;
            this.travelTimeMinutes = travelTimeMinutes;
            this.blocked = false;
        }

        public String getFromNode() { return fromNode; }
        public String getToNode() { return toNode; }
        public String getRoadName() { return roadName; }
        public double getDistanceKm() { return distanceKm; }
        public double getTravelTimeMinutes() { return travelTimeMinutes; }
        public boolean isBlocked() { return blocked; }
        public void setBlocked(boolean blocked) { this.blocked = blocked; }
        public String getBlockReason() { return blockReason; }
        public void setBlockReason(String blockReason) { this.blockReason = blockReason; }

        public String getNormalizedKey() {
            return fromNode.compareTo(toNode) <= 0
                    ? fromNode + "<->" + toNode
                    : toNode + "<->" + fromNode;
        }
    }

    private final Set<String> nodes = Collections.synchronizedSet(new HashSet<>());
    private final Map<String, InternalRoadEdge> edgesByKey = new ConcurrentHashMap<>();

    public RoadNetworkServiceImpl() {
        initDefaultTopology();
    }

    private void initDefaultTopology() {
        nodes.clear();
        edgesByKey.clear();

        // Register Canonical Zones
        String zoneA = "Zone A";
        String zoneB = "Zone B";
        String zoneC = "Zone C";
        String zoneD = "Zone D";

        nodes.add(zoneA);
        nodes.add(zoneB);
        nodes.add(zoneC);
        nodes.add(zoneD);

        // Core Overland Arterials (Simulated values)
        addEdgeInternal(zoneA, zoneB, "Highway 1 (North-Central Corridor)", 12.5, 18.0);
        addEdgeInternal(zoneA, zoneC, "Valley Road (North-East Connector)", 20.0, 30.0);
        addEdgeInternal(zoneB, zoneC, "East Ring Expressway", 10.0, 15.0);
        addEdgeInternal(zoneB, zoneD, "West Arterial Boulevard", 14.0, 22.0);
        addEdgeInternal(zoneC, zoneD, "Southern Bypass Road", 22.0, 35.0);
        addEdgeInternal(zoneA, zoneD, "Hillcrest Alternate Pass", 26.0, 40.0);

        // Pre-register canonical relief supply depots connected to their respective home zones
        addEdgeInternal("Depot 1", zoneA, "Depot 1 Access Link", 2.0, 4.0);
        addEdgeInternal("Depot 2", zoneD, "Depot 2 Access Link", 2.0, 4.0);
    }

    private void addEdgeInternal(String from, String to, String name, double distanceKm, double travelTimeMinutes) {
        nodes.add(from);
        nodes.add(to);
        InternalRoadEdge edge = new InternalRoadEdge(from, to, name, distanceKm, travelTimeMinutes);
        edgesByKey.put(edge.getNormalizedKey(), edge);
    }

    @Override
    public RoadNetworkDTO getRoadNetwork() {
        List<String> sortedNodes = new ArrayList<>(nodes);
        Collections.sort(sortedNodes);

        List<RoadEdgeDTO> edgeDTOs = edgesByKey.values().stream()
                .map(e -> new RoadEdgeDTO(e.getFromNode(), e.getToNode(), e.getRoadName(),
                        e.getDistanceKm(), e.getTravelTimeMinutes(), e.isBlocked()))
                .sorted(Comparator.comparing(RoadEdgeDTO::getFromNode).thenComparing(RoadEdgeDTO::getToNode))
                .toList();

        return new RoadNetworkDTO(sortedNodes, edgeDTOs);
    }

    @Override
    public void blockRoad(String fromNode, String toNode, String reason) {
        if (fromNode == null || toNode == null) return;
        String key = normalizeKey(fromNode, toNode);
        InternalRoadEdge edge = edgesByKey.get(key);
        if (edge != null) {
            edge.setBlocked(true);
            edge.setBlockReason(reason != null ? reason : "Road blocked due to flooding");
            log.info("Road segment '{}' blocked. Reason: {}", key, reason);
        } else {
            log.warn("Attempted to block non-existent road segment: {}", key);
        }
    }

    @Override
    public void unblockRoad(String fromNode, String toNode) {
        if (fromNode == null || toNode == null) return;
        String key = normalizeKey(fromNode, toNode);
        InternalRoadEdge edge = edgesByKey.get(key);
        if (edge != null) {
            edge.setBlocked(false);
            edge.setBlockReason(null);
            log.info("Road segment '{}' unblocked", key);
        }
    }

    @Override
    public void resetRoadNetwork() {
        initDefaultTopology();
        log.info("Simulated road network reset to default unblocked topology");
    }

    @Override
    public boolean isEdgeBlocked(String fromNode, String toNode) {
        if (fromNode == null || toNode == null) return false;
        InternalRoadEdge edge = edgesByKey.get(normalizeKey(fromNode, toNode));
        return edge != null && edge.isBlocked();
    }

    @Override
    public void registerLocationIfAbsent(String locationName, String connectedZoneName) {
        if (locationName == null || locationName.trim().isEmpty()) return;
        String loc = locationName.trim();

        String targetZone;
        if (connectedZoneName != null && nodes.contains(connectedZoneName.trim())) {
            targetZone = connectedZoneName.trim();
        } else if (loc.equalsIgnoreCase("Depot 2") || loc.toUpperCase().contains("DEPOT 2") || loc.toUpperCase().contains("DEPOT_2") || loc.equalsIgnoreCase("D2")) {
            targetZone = "Zone D";
        } else {
            targetZone = "Zone A";
        }

        if (nodes.contains(loc)) {
            String key = normalizeKey(loc, targetZone);
            if (edgesByKey.containsKey(key)) {
                return;
            }
        }

        addEdgeInternal(loc, targetZone, loc + " Access Link", 2.0, 4.0);
        log.info("Registered location '{}' connected to '{}' in simulated road network", loc, targetZone);
    }

    @Override
    public PathResult findShortestPath(String startLocation, String targetLocation) {
        if (startLocation == null || targetLocation == null) {
            return PathResult.unreachable(String.valueOf(startLocation), String.valueOf(targetLocation), "Locations cannot be null");
        }

        String start = startLocation.trim();
        String target = targetLocation.trim();

        if (start.equalsIgnoreCase(target)) {
            return PathResult.singleNode(start);
        }

        if (!nodes.contains(start)) {
            return PathResult.unreachable(start, target, "Start location '" + start + "' is not registered in the road network");
        }
        if (!nodes.contains(target)) {
            return PathResult.unreachable(start, target, "Target location '" + target + "' is not registered in the road network");
        }

        // Dijkstra's algorithm prioritizing travel time
        Map<String, Double> minTimes = new HashMap<>();
        Map<String, Double> minDistances = new HashMap<>();
        Map<String, String> previousNode = new HashMap<>();
        Map<String, InternalRoadEdge> previousEdge = new HashMap<>();

        for (String node : nodes) {
            minTimes.put(node, Double.POSITIVE_INFINITY);
            minDistances.put(node, Double.POSITIVE_INFINITY);
        }
        minTimes.put(start, 0.0);
        minDistances.put(start, 0.0);

        record NodeCost(String nodeName, double cost) {}
        PriorityQueue<NodeCost> pq = new PriorityQueue<>(Comparator.comparingDouble(NodeCost::cost));
        pq.add(new NodeCost(start, 0.0));

        Set<String> visited = new HashSet<>();

        while (!pq.isEmpty()) {
            NodeCost current = pq.poll();
            String u = current.nodeName();

            if (visited.contains(u)) continue;
            visited.add(u);

            if (u.equals(target)) break;

            for (InternalRoadEdge edge : getAdjacentEdges(u)) {
                if (edge.isBlocked()) continue;

                String v = edge.getFromNode().equals(u) ? edge.getToNode() : edge.getFromNode();
                if (visited.contains(v)) continue;

                double newTime = minTimes.get(u) + edge.getTravelTimeMinutes();
                double newDist = minDistances.get(u) + edge.getDistanceKm();

                if (newTime < minTimes.get(v)) {
                    minTimes.put(v, newTime);
                    minDistances.put(v, newDist);
                    previousNode.put(v, u);
                    previousEdge.put(v, edge);
                    pq.add(new NodeCost(v, newTime));
                }
            }
        }

        if (!visited.contains(target) || minTimes.get(target) == Double.POSITIVE_INFINITY) {
            return PathResult.unreachable(start, target, "All overland paths are blocked or no connecting roads exist");
        }

        // Reconstruct path
        List<String> nodePath = new ArrayList<>();
        List<String> edgePath = new ArrayList<>();
        String curr = target;

        while (curr != null) {
            nodePath.add(0, curr);
            InternalRoadEdge edge = previousEdge.get(curr);
            if (edge != null) {
                edgePath.add(0, edge.getRoadName());
            }
            curr = previousNode.get(curr);
        }

        return new PathResult(
                true,
                nodePath,
                edgePath,
                minDistances.get(target),
                minTimes.get(target),
                null
        );
    }

    private List<InternalRoadEdge> getAdjacentEdges(String node) {
        List<InternalRoadEdge> adj = new ArrayList<>();
        for (InternalRoadEdge edge : edgesByKey.values()) {
            if (edge.getFromNode().equals(node) || edge.getToNode().equals(node)) {
                adj.add(edge);
            }
        }
        return adj;
    }

    private String normalizeKey(String a, String b) {
        return a.compareTo(b) <= 0 ? a + "<->" + b : b + "<->" + a;
    }
}


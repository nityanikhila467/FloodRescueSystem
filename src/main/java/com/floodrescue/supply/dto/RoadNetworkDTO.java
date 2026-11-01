package com.floodrescue.supply.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO providing a complete view of Person 3's simulated land road network.
 */
public class RoadNetworkDTO {

    private List<String> nodes = new ArrayList<>();
    private List<RoadEdgeDTO> edges = new ArrayList<>();
    private int totalNodes;
    private int totalEdges;
    private int blockedEdgesCount;
    private String simulationDisclaimer;

    public RoadNetworkDTO() {
    }

    public RoadNetworkDTO(List<String> nodes, List<RoadEdgeDTO> edges) {
        this.nodes = nodes != null ? nodes : new ArrayList<>();
        this.edges = edges != null ? edges : new ArrayList<>();
        this.totalNodes = this.nodes.size();
        this.totalEdges = this.edges.size();
        this.blockedEdgesCount = (int) this.edges.stream().filter(RoadEdgeDTO::isBlocked).count();
        this.simulationDisclaimer = "DEMO SIMULATION: All road topology, edge distances (km), and transit times (mins) " +
                "are simulated land models and do NOT represent live GIS or waterway data.";
    }

    public List<String> getNodes() {
        return nodes;
    }

    public void setNodes(List<String> nodes) {
        this.nodes = nodes;
    }

    public List<RoadEdgeDTO> getEdges() {
        return edges;
    }

    public void setEdges(List<RoadEdgeDTO> edges) {
        this.edges = edges;
    }

    public int getTotalNodes() {
        return totalNodes;
    }

    public void setTotalNodes(int totalNodes) {
        this.totalNodes = totalNodes;
    }

    public int getTotalEdges() {
        return totalEdges;
    }

    public void setTotalEdges(int totalEdges) {
        this.totalEdges = totalEdges;
    }

    public int getBlockedEdgesCount() {
        return blockedEdgesCount;
    }

    public void setBlockedEdgesCount(int blockedEdgesCount) {
        this.blockedEdgesCount = blockedEdgesCount;
    }

    public String getSimulationDisclaimer() {
        return simulationDisclaimer;
    }

    public void setSimulationDisclaimer(String simulationDisclaimer) {
        this.simulationDisclaimer = simulationDisclaimer;
    }
}


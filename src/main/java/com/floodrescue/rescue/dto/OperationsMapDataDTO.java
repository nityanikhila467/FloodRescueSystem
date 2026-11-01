package com.floodrescue.rescue.dto;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Composite REST payload delivering the complete state of the Operations Map canvas,
 * including topological nodes, waterway edges, active blockages, and active missions.
 */
public class OperationsMapDataDTO {

    private List<WaterwayMapNodeDTO> nodes = new ArrayList<>();
    private List<WaterwayMapEdgeDTO> edges = new ArrayList<>();
    private Set<String> activeBlockedEdges = new HashSet<>();
    private List<ActiveMissionMapDTO> activeMissions = new ArrayList<>();
    private int totalActiveMissions;
    private int totalBlockedEdges;

    public OperationsMapDataDTO() {
    }

    public List<WaterwayMapNodeDTO> getNodes() {
        return nodes;
    }

    public void setNodes(List<WaterwayMapNodeDTO> nodes) {
        this.nodes = nodes != null ? nodes : new ArrayList<>();
    }

    public List<WaterwayMapEdgeDTO> getEdges() {
        return edges;
    }

    public void setEdges(List<WaterwayMapEdgeDTO> edges) {
        this.edges = edges != null ? edges : new ArrayList<>();
    }

    public Set<String> getActiveBlockedEdges() {
        return activeBlockedEdges;
    }

    public void setActiveBlockedEdges(Set<String> activeBlockedEdges) {
        this.activeBlockedEdges = activeBlockedEdges != null ? activeBlockedEdges : new HashSet<>();
    }

    public List<ActiveMissionMapDTO> getActiveMissions() {
        return activeMissions;
    }

    public void setActiveMissions(List<ActiveMissionMapDTO> activeMissions) {
        this.activeMissions = activeMissions != null ? activeMissions : new ArrayList<>();
    }

    public int getTotalActiveMissions() {
        return totalActiveMissions;
    }

    public void setTotalActiveMissions(int totalActiveMissions) {
        this.totalActiveMissions = totalActiveMissions;
    }

    public int getTotalBlockedEdges() {
        return totalBlockedEdges;
    }

    public void setTotalBlockedEdges(int totalBlockedEdges) {
        this.totalBlockedEdges = totalBlockedEdges;
    }
}


package com.floodrescue.rescue.dto;

import com.floodrescue.rescue.domain.model.Shelter;
import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;

import java.util.List;

/**
 * REST transfer object exposing available operational boats, teams, and destination shelters.
 * All demonstration entities are prominently labelled with [DEMO DATA].
 */
public class ResourceSummaryDTO {

    private boolean demoData = true;
    private List<BoatResource> boats;
    private List<RescueTeamResource> teams;
    private List<Shelter> shelters;

    public ResourceSummaryDTO() {
    }

    public ResourceSummaryDTO(List<BoatResource> boats, List<RescueTeamResource> teams, List<Shelter> shelters) {
        this.boats = boats;
        this.teams = teams;
        this.shelters = shelters;
        this.demoData = true;
    }

    public boolean isDemoData() { return demoData; }
    public void setDemoData(boolean demoData) { this.demoData = demoData; }

    public List<BoatResource> getBoats() { return boats; }
    public void setBoats(List<BoatResource> boats) { this.boats = boats; }

    public List<RescueTeamResource> getTeams() { return teams; }
    public void setTeams(List<RescueTeamResource> teams) { this.teams = teams; }

    public List<Shelter> getShelters() { return shelters; }
    public void setShelters(List<Shelter> shelters) { this.shelters = shelters; }
}


package com.floodrescue.rescue.gateway;

import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;

import java.util.List;
import java.util.Optional;

/**
 * Technology-neutral integration contract for the Resource Management module.
 * Serves as the single source of truth for boat and rescue team availability.
 */
public interface ResourceGateway {

    /**
     * Queries all registered boats regardless of current allocation.
     */
    List<BoatResource> getAllBoats();

    /**
     * Queries boats that are operational and currently unallocated.
     */
    List<BoatResource> getAvailableBoats();

    /**
     * Retrieves an individual boat by its identifier.
     */
    Optional<BoatResource> getBoatById(String boatId);

    /**
     * Queries all registered rescue teams.
     */
    List<RescueTeamResource> getAllTeams();

    /**
     * Queries rescue teams currently available for dispatch.
     */
    List<RescueTeamResource> getAvailableTeams();

    /**
     * Retrieves an individual team by its identifier.
     */
    Optional<RescueTeamResource> getTeamById(String teamId);

    /**
     * Advisory check: tests whether the specified boat and team are currently available.
     */
    boolean checkAvailability(String boatId, String teamId);

    /**
     * Locks and confirms resource reservation at plan approval time.
     * Enforces two-phase verification: atomic and idempotent.
     *
     * @param planId plan identifier requesting reservation
     * @param boatId boat to lock
     * @param teamId team to lock
     * @return true if reservation succeeded; false if a conflict occurred
     */
    boolean reserveResources(String planId, String boatId, String teamId);

    /**
     * Releases previously reserved resources upon mission completion or cancellation.
     */
    void releaseResources(String planId, String boatId, String teamId);
}


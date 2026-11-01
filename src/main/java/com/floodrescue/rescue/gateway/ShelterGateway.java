package com.floodrescue.rescue.gateway;

import com.floodrescue.rescue.domain.model.Shelter;

import java.util.List;
import java.util.Optional;

/**
 * Technology-neutral integration contract for evacuation destination shelters.
 */
public interface ShelterGateway {

    /**
     * Lists all monitored evacuation shelters.
     */
    List<Shelter> getAllShelters();

    /**
     * Queries shelters that are open and have at least the required remaining capacity.
     */
    List<Shelter> getAvailableShelters(int requiredCapacity, boolean requireMedicalSupport);

    /**
     * Retrieves an individual shelter by ID.
     */
    Optional<Shelter> getShelterById(String shelterId);

    /**
     * Atomically reserves shelter bed capacity during plan approval.
     */
    boolean reserveShelterCapacity(String shelterId, int count);

    /**
     * Releases reserved capacity if a plan is cancelled or modified.
     */
    void releaseShelterCapacity(String shelterId, int count);

    /**
     * Admits evacuees into the shelter upon physical arrival.
     */
    void admitEvacuees(String shelterId, int count);
}


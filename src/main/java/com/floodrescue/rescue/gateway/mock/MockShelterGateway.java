package com.floodrescue.rescue.gateway.mock;

import com.floodrescue.rescue.domain.model.Shelter;
import com.floodrescue.rescue.gateway.ShelterGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * [DEMO DATA - SHELTER LOGISTICS MOCK]
 * Development mock simulating destination evacuation shelters.
 */
@Component
public class MockShelterGateway implements ShelterGateway {

    private static final Logger log = LoggerFactory.getLogger(MockShelterGateway.class);

    private final Map<String, Shelter> shelters = new ConcurrentHashMap<>();

    public MockShelterGateway() {
        seedDemoShelters();
    }

    private void seedDemoShelters() {
        addShelter(new Shelter("SHELTER-1", "[DEMO DATA] North Civic Arena Triage Center", 1,
                "100 North Basin Blvd", 250, 45, 0, true, true));

        addShelter(new Shelter("SHELTER-2", "[DEMO DATA] Central High School Fieldhouse", 2,
                "450 Main Academic Way", 120, 80, 0, true, false));

        addShelter(new Shelter("SHELTER-3", "[DEMO DATA] South Highland Relief Complex", 4,
                "89 Highland Ridge Road", 180, 15, 0, true, true));

        addShelter(new Shelter("SHELTER-4", "[DEMO DATA] East Bay Community Center", 3,
                "12 Coastal Harbor Pier", 100, 20, 0, true, false));
    }

    private void addShelter(Shelter s) {
        shelters.put(s.getShelterId(), s);
    }

    @Override
    public List<Shelter> getAllShelters() {
        return Collections.unmodifiableList(new ArrayList<>(shelters.values()));
    }

    @Override
    public List<Shelter> getAvailableShelters(int requiredCapacity, boolean requireMedicalSupport) {
        return shelters.values().stream()
                .filter(Shelter::isOpen)
                .filter(s -> s.canAccommodate(requiredCapacity))
                .filter(s -> !requireMedicalSupport || s.isMedicalSupportAvailable())
                .toList();
    }

    @Override
    public Optional<Shelter> getShelterById(String shelterId) {
        if (shelterId == null) return Optional.empty();
        return Optional.ofNullable(shelters.get(shelterId));
    }

    @Override
    public synchronized boolean reserveShelterCapacity(String shelterId, int count) {
        Shelter s = shelters.get(shelterId);
        if (s == null) {
            log.warn("[DEMO DATA - SHELTER LOGISTICS MOCK] Shelter {} not found", shelterId);
            return false;
        }
        boolean ok = s.reserve(count);
        if (ok) {
            log.info("[DEMO DATA - SHELTER LOGISTICS MOCK] Reserved {} spots at {} (Remaining: {})",
                    count, s.getName(), s.getRemainingCapacity());
        }
        return ok;
    }

    @Override
    public synchronized void releaseShelterCapacity(String shelterId, int count) {
        Shelter s = shelters.get(shelterId);
        if (s != null) {
            s.releaseReservation(count);
            log.info("[DEMO DATA - SHELTER LOGISTICS MOCK] Released {} reserved spots at {}", count, s.getName());
        }
    }

    @Override
    public synchronized void admitEvacuees(String shelterId, int count) {
        Shelter s = shelters.get(shelterId);
        if (s != null) {
            s.admit(count);
            log.info("[DEMO DATA - SHELTER LOGISTICS MOCK] Admitted {} evacuees into {} (Current Occupancy: {}/{})",
                    count, s.getName(), s.getCurrentOccupancy(), s.getTotalCapacity());
        }
    }
}


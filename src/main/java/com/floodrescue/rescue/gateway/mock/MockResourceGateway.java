package com.floodrescue.rescue.gateway.mock;

import com.floodrescue.rescue.gateway.ResourceGateway;
import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;
import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * [DEMO DATA - RESOURCE MODULE MOCK & SHARED FLEET ADAPTER]
 * Connects Person 2's Rescue Planning to the unified Person 3 Transport Fleet.
 * Boats are read live from DeliveryVehicleRepository (type BOAT).
 * Enforces two-phase verification and strictly prevents double-booking across supply & rescue missions.
 */
@Component
public class MockResourceGateway implements ResourceGateway {

    private static final Logger log = LoggerFactory.getLogger(MockResourceGateway.class);

    private final DeliveryVehicleRepository deliveryVehicleRepository;
    private final Map<String, BoatResource> fallbackBoats = new ConcurrentHashMap<>();
    private final Map<String, RescueTeamResource> teams = new ConcurrentHashMap<>();

    // Tracks which plan holds which resource reservation (planId -> resourceId)
    private final Map<String, String> boatReservationsByPlan = new ConcurrentHashMap<>();
    private final Map<String, String> teamReservationsByPlan = new ConcurrentHashMap<>();

    public MockResourceGateway() {
        this(null);
    }

    @Autowired
    public MockResourceGateway(@Autowired(required = false) DeliveryVehicleRepository deliveryVehicleRepository) {
        this.deliveryVehicleRepository = deliveryVehicleRepository;
        seedDemoResources();
    }

    private void seedDemoResources() {
        // Fallback Boats for standalone tests without JPA persistence
        addFallbackBoat(new BoatResource("BOAT-01", "[DEMO DATA] Zodiac Swift-1", "INFLATABLE_IRB", 6, 25.0, 0.3, true,
                Arrays.asList("LIFE_JACKETS", "TRAUMA_FIRST_AID_KIT", "THROW_BAGS"), true));

        addFallbackBoat(new BoatResource("BOAT-02", "[DEMO DATA] Rescue RIB-Alpha", "RIGID_HULLED_RIB", 14, 35.0, 0.5, true,
                Arrays.asList("LIFE_JACKETS", "STRETCHER", "TRAUMA_FIRST_AID_KIT", "OXYGEN_KIT"), true));

        addFallbackBoat(new BoatResource("BOAT-03", "[DEMO DATA] Flood Flat-Bottom 1", "FLAT_BOTTOM_ALUMINUM", 22, 18.0, 0.4, false,
                Arrays.asList("LIFE_JACKETS", "PEDIATRIC_PFD", "BLANKETS"), true));

        addFallbackBoat(new BoatResource("BOAT-04", "[DEMO DATA] Evacuation Barge Atlas", "HEAVY_TRANSPORT_BARGE", 35, 12.0, 0.7, false,
                Arrays.asList("LIFE_JACKETS", "WHEELCHAIR_RAMP", "STRETCHER", "BLANKETS"), true));

        // [DEMO DATA] Seeded Rescue Teams
        addTeam(new RescueTeamResource("TEAM-01", "[DEMO DATA] Task Force Swift Alpha", 4,
                Arrays.asList("SWIFT_WATER_RESCUE", "PARAMEDIC_TRIAGE", "BOAT_OPERATOR"), "Zone A", true));

        addTeam(new RescueTeamResource("TEAM-02", "[DEMO DATA] Water Rescue Unit 2", 4,
                Arrays.asList("SWIFT_WATER_RESCUE", "EVACUATION_TRANSPORT", "NIGHT_VISION"), "Zone B", true));

        addTeam(new RescueTeamResource("TEAM-03", "[DEMO DATA] Community Evac Corps", 6,
                Arrays.asList("EVACUATION_TRANSPORT", "PEDIATRIC_CARE", "ELDERLY_MOBILITY_SUPPORT"), "Zone C", true));

        addTeam(new RescueTeamResource("TEAM-04", "[DEMO DATA] Tactical Dive & Trauma Unit", 3,
                Arrays.asList("CRITICAL_CARE", "SWIFT_WATER_RESCUE", "DIVE_RESCUE"), "Zone A", true));
    }

    private void addFallbackBoat(BoatResource b) {
        fallbackBoats.put(b.getBoatId(), b);
    }

    private void addTeam(RescueTeamResource t) {
        teams.put(t.getTeamId(), t);
    }

    private BoatResource toBoatResource(DeliveryVehicle v) {
        String boatId = v.getRegistrationNumber();
        String name = v.getName() != null && !v.getName().trim().isEmpty() ? v.getName().trim() : v.getRegistrationNumber();
        int cap = v.getPassengerCapacity() != null && v.getPassengerCapacity() > 0 ? v.getPassengerCapacity() : 8;
        double draft = v.getDraftDepthMeters() != null ? v.getDraftDepthMeters() : 0.4;
        boolean swift = v.getSwiftWaterCapable() != null ? v.getSwiftWaterCapable() : true;

        String boatType = "INFLATABLE_IRB";
        if (cap > 25) boatType = "HEAVY_TRANSPORT_BARGE";
        else if (cap > 15) boatType = "FLAT_BOTTOM_ALUMINUM";
        else if (cap > 8) boatType = "RIGID_HULLED_RIB";

        List<String> gear = swift
                ? List.of("LIFE_JACKETS", "TRAUMA_FIRST_AID_KIT", "THROW_BAGS")
                : List.of("LIFE_JACKETS", "BLANKETS");

        return new BoatResource(boatId, name, boatType, cap, 25.0, draft, swift, gear, v.isAvailable() && v.isActive()) {
            @Override
            public void setAvailable(boolean available) {
                super.setAvailable(available);
                if (deliveryVehicleRepository != null) {
                    deliveryVehicleRepository.findByRegistrationNumber(boatId).ifPresent(veh -> {
                        veh.setAvailable(available);
                        deliveryVehicleRepository.save(veh);
                    });
                }
                BoatResource fb = fallbackBoats.get(boatId);
                if (fb != null) {
                    fb.setAvailable(available);
                }
            }
        };
    }

    @Override
    public List<BoatResource> getAllBoats() {
        if (deliveryVehicleRepository != null) {
            List<DeliveryVehicle> vehicles = deliveryVehicleRepository.findByVehicleType(VehicleType.BOAT);
            if (!vehicles.isEmpty()) {
                return vehicles.stream().map(this::toBoatResource).toList();
            }
        }
        return Collections.unmodifiableList(new ArrayList<>(fallbackBoats.values()));
    }

    @Override
    public List<BoatResource> getAvailableBoats() {
        if (deliveryVehicleRepository != null) {
            List<DeliveryVehicle> vehicles = deliveryVehicleRepository.findByVehicleType(VehicleType.BOAT);
            if (!vehicles.isEmpty()) {
                return vehicles.stream()
                        .filter(v -> v.isActive() && v.isAvailable())
                        .map(this::toBoatResource)
                        .toList();
            }
        }
        return fallbackBoats.values().stream().filter(BoatResource::isAvailable).toList();
    }

    @Override
    public Optional<BoatResource> getBoatById(String boatId) {
        if (boatId == null) return Optional.empty();
        if (deliveryVehicleRepository != null) {
            Optional<DeliveryVehicle> byReg = deliveryVehicleRepository.findByRegistrationNumber(boatId.trim());
            if (byReg.isPresent()) {
                return byReg.map(this::toBoatResource);
            }
            try {
                Long vid = Long.parseLong(boatId.trim());
                Optional<DeliveryVehicle> byId = deliveryVehicleRepository.findById(vid);
                if (byId.isPresent()) {
                    return byId.map(this::toBoatResource);
                }
            } catch (NumberFormatException ignored) {}
        }
        return Optional.ofNullable(fallbackBoats.get(boatId));
    }

    @Override
    public List<RescueTeamResource> getAllTeams() {
        return Collections.unmodifiableList(new ArrayList<>(teams.values()));
    }

    @Override
    public List<RescueTeamResource> getAvailableTeams() {
        return teams.values().stream().filter(RescueTeamResource::isAvailable).toList();
    }

    @Override
    public Optional<RescueTeamResource> getTeamById(String teamId) {
        if (teamId == null) return Optional.empty();
        return Optional.ofNullable(teams.get(teamId));
    }

    @Override
    public synchronized boolean checkAvailability(String boatId, String teamId) {
        if (boatId == null || teamId == null) return false;
        RescueTeamResource t = teams.get(teamId);
        if (t == null || !t.isAvailable()) return false;

        if (deliveryVehicleRepository != null) {
            Optional<DeliveryVehicle> vOpt = deliveryVehicleRepository.findByRegistrationNumber(boatId.trim());
            if (vOpt.isEmpty()) {
                try {
                    vOpt = deliveryVehicleRepository.findById(Long.parseLong(boatId.trim()));
                } catch (NumberFormatException ignored) {}
            }
            if (vOpt.isPresent()) {
                DeliveryVehicle v = vOpt.get();
                return v.isActive() && v.isAvailable();
            }
        }
        BoatResource b = fallbackBoats.get(boatId);
        return b != null && b.isAvailable();
    }

    @Override
    public synchronized boolean reserveResources(String planId, String boatId, String teamId) {
        if (planId == null || boatId == null || teamId == null) {
            return false;
        }

        // Handle idempotent retry for same plan
        if (boatId.equals(boatReservationsByPlan.get(planId)) && teamId.equals(teamReservationsByPlan.get(planId))) {
            return true;
        }

        RescueTeamResource team = teams.get(teamId);
        if (team == null || !team.isAvailable()) {
            log.warn("[SHARED FLEET GATEWAY] Reservation rejected for plan {}: team unavailable ({})",
                    planId, teamId);
            return false;
        }

        if (deliveryVehicleRepository != null) {
            Optional<DeliveryVehicle> vOpt = deliveryVehicleRepository.findByRegistrationNumber(boatId.trim());
            if (vOpt.isEmpty()) {
                try {
                    vOpt = deliveryVehicleRepository.findById(Long.parseLong(boatId.trim()));
                } catch (NumberFormatException ignored) {}
            }

            if (vOpt.isEmpty() || !vOpt.get().isActive() || !vOpt.get().isAvailable()) {
                log.warn("[SHARED FLEET GATEWAY] Reservation rejected for plan {}: boat {} is unavailable, inactive, or already booked",
                        planId, boatId);
                return false;
            }

            DeliveryVehicle vehicle = vOpt.get();
            vehicle.setAvailable(false);
            deliveryVehicleRepository.save(vehicle);
        }
        BoatResource boat = fallbackBoats.get(boatId);
        if (boat != null) {
            boat.setAvailable(false);
        }

        // Lock team and record reservations
        team.setAvailable(false);
        boatReservationsByPlan.put(planId, boatId);
        teamReservationsByPlan.put(planId, teamId);

        log.info("[SHARED FLEET GATEWAY] Locked reservation for plan {}: Boat {} & Team {}",
                planId, boatId, teamId);
        return true;
    }

    @Override
    public synchronized void releaseResources(String planId, String boatId, String teamId) {
        if (planId != null) {
            boatReservationsByPlan.remove(planId);
            teamReservationsByPlan.remove(planId);
        }

        if (boatId != null) {
            if (deliveryVehicleRepository != null) {
                Optional<DeliveryVehicle> vOpt = deliveryVehicleRepository.findByRegistrationNumber(boatId.trim());
                if (vOpt.isEmpty()) {
                    try {
                        vOpt = deliveryVehicleRepository.findById(Long.parseLong(boatId.trim()));
                    } catch (NumberFormatException ignored) {}
                }
                vOpt.ifPresent(v -> {
                    v.setAvailable(true);
                    deliveryVehicleRepository.save(v);
                    log.info("[SHARED FLEET GATEWAY] Released boat {} to Transport Fleet", v.getRegistrationNumber());
                });
            }
            BoatResource b = fallbackBoats.get(boatId);
            if (b != null) b.setAvailable(true);
        }

        if (teamId != null) {
            RescueTeamResource t = teams.get(teamId);
            if (t != null) t.setAvailable(true);
        }

        log.info("[SHARED FLEET GATEWAY] Released resources for plan {}: Boat {} & Team {}",
                planId, boatId, teamId);
    }
}


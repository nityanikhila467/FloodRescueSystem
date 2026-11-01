package com.floodrescue.supply.service;

import com.floodrescue.model.RescueRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.AccessDifficulty;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.rescue.gateway.ResourceGateway;
import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.optimization.OptimizationResult;
import com.floodrescue.rescue.service.RescuePlanningService;
import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.dto.DeliveryVehicleResponseDTO;
import com.floodrescue.supply.dto.RegisterVehicleRequestDTO;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DisplayName("Shared Transport Fleet & Unified Pool Tests across Supply & Rescue")
class SharedFleetIntegrationTest {

    @Autowired
    private DeliveryFleetService deliveryFleetService;

    @Autowired
    private DeliveryVehicleRepository deliveryVehicleRepository;

    @Autowired
    private ResourceGateway resourceGateway;

    @Autowired
    private RescuePlanningService rescuePlanningService;

    @Autowired
    private EmergencyRequestRepository emergencyRequestRepository;

    @Autowired
    private ZoneRepository zoneRepository;

    private Zone zoneA;

    @BeforeEach
    void setUp() {
        zoneA = zoneRepository.findAll().stream()
                .filter(z -> "Zone A".equalsIgnoreCase(z.getZoneName()))
                .findFirst()
                .orElseGet(() -> zoneRepository.save(new Zone("Zone A", "HIGH", 5000, 2.5)));

        // Reset resource availability
        for (BoatResource b : resourceGateway.getAllBoats()) {
            b.setAvailable(true);
        }
    }

    @Test
    @DisplayName("Requirement 6.1: A vehicle in transit or reserved is hidden from both supply and rescue available dropdowns")
    void testVehicleInTransitHiddenFromBothDropdowns() {
        String regNumber = ("TEST-INTRANSIT-" + UUID.randomUUID().toString().substring(0, 8)).toUpperCase();
        RegisterVehicleRequestDTO regReq = new RegisterVehicleRequestDTO(
                regNumber,
                VehicleType.BOAT,
                "In-Transit Verification Boat",
                12,
                0.4,
                true,
                "Available initially"
        );
        DeliveryVehicleResponseDTO registered = deliveryFleetService.registerVehicle(regReq);
        assertNotNull(registered);

        // Initially available in both
        List<DeliveryVehicleResponseDTO> availableSupply = deliveryFleetService.getAvailableVehicles();
        assertTrue(availableSupply.stream().anyMatch(v -> regNumber.equals(v.getRegistrationNumber())),
                "Initially available in supply fleet");

        List<BoatResource> availableRescue = resourceGateway.getAvailableBoats();
        assertTrue(availableRescue.stream().anyMatch(b -> regNumber.equals(b.getBoatId())),
                "Initially available in rescue gateway");

        // Put vehicle in transit / mark unavailable
        DeliveryVehicle vehicle = deliveryVehicleRepository.findByRegistrationNumber(regNumber).orElseThrow();
        vehicle.setAvailable(false);
        deliveryVehicleRepository.save(vehicle);

        // Verify hidden from supply available vehicles
        List<DeliveryVehicleResponseDTO> updatedSupply = deliveryFleetService.getAvailableVehicles();
        assertFalse(updatedSupply.stream().anyMatch(v -> regNumber.equals(v.getRegistrationNumber())),
                "Vehicle in transit must NOT appear in supply available vehicles");

        // Verify hidden from rescue available boats
        List<BoatResource> updatedRescue = resourceGateway.getAvailableBoats();
        assertFalse(updatedRescue.stream().anyMatch(b -> regNumber.equals(b.getBoatId())),
                "Vehicle in transit must NOT appear in rescue available boats");
    }

    @Test
    @DisplayName("Requirement 6.2: A boat registered through the Transport Fleet form appears in rescue planning")
    void testBoatRegisteredThroughFormAppearsInRescuePlanning() {
        String regNumber = ("BOAT-NEW-" + UUID.randomUUID().toString().substring(0, 8)).toUpperCase();
        RegisterVehicleRequestDTO regReq = new RegisterVehicleRequestDTO(
                regNumber,
                VehicleType.BOAT,
                "Interceptor Swift-99",
                16,
                0.35,
                true,
                "Swift-water certified newly registered boat"
        );
        DeliveryVehicleResponseDTO registered = deliveryFleetService.registerVehicle(regReq);
        assertEquals(VehicleType.BOAT, registered.getVehicleType());
        assertEquals("Interceptor Swift-99", registered.getName());
        assertEquals(16, registered.getPassengerCapacity());
        assertTrue(registered.getSwiftWaterCapable());

        // Verify available through ResourceGateway
        Optional<BoatResource> boatOpt = resourceGateway.getBoatById(regNumber);
        assertTrue(boatOpt.isPresent(), "Registered boat must be discoverable through ResourceGateway");
        BoatResource boat = boatOpt.get();
        assertEquals(regNumber, boat.getBoatId());
        assertEquals("Interceptor Swift-99", boat.getName());
        assertEquals(16, boat.getPassengerCapacity());
        assertTrue(boat.isSwiftWaterCapable());
        assertTrue(boat.isAvailable());

        // Create a rescue request
        RescueRequest req = new RescueRequest(14, AccessDifficulty.EASY, "Moderate flooded street, 1.2m depth");
        req.setZone(zoneA);
        req.setSeverity(Severity.HIGH);
        req.setStatus(RequestStatus.QUEUED);
        RescueRequest savedReq = emergencyRequestRepository.save(req);

        // Generate rescue plans
        OptimizationResult optResult = rescuePlanningService.generatePlansForRequest(savedReq.getRequestId());
        assertTrue(optResult.isFeasible(), "Rescue planning should generate feasible plans");

        // Verify that candidate plans evaluate and include this new boat
        boolean evaluatedNewBoat = optResult.getFeasiblePlans().stream()
                .anyMatch(p -> regNumber.equals(p.getBoatId()));
        assertTrue(evaluatedNewBoat, "The newly registered fleet boat must appear in generated candidate rescue plans");
    }

    @Test
    @DisplayName("Requirement 6.3: Double-booking refused across supply delivery and rescue planning")
    void testDoubleBookingRefused() {
        String regNumber = ("BOAT-LOCK-" + UUID.randomUUID().toString().substring(0, 8)).toUpperCase();
        RegisterVehicleRequestDTO regReq = new RegisterVehicleRequestDTO(
                regNumber,
                VehicleType.BOAT,
                "Dual-Mission Hydro Boat",
                10,
                0.3,
                true,
                "Shared pool boat"
        );
        deliveryFleetService.registerVehicle(regReq);

        // 1. Reserve the boat for a rescue mission
        String planId1 = "PLAN-RES-" + UUID.randomUUID().toString().substring(0, 6);
        boolean locked = resourceGateway.reserveResources(planId1, regNumber, "TEAM-01");
        assertTrue(locked, "First reservation for rescue must succeed");

        // 2. Double-booking check: cannot reserve again for another rescue plan
        String planId2 = "PLAN-RES-" + UUID.randomUUID().toString().substring(0, 6);
        assertFalse(resourceGateway.checkAvailability(regNumber, "TEAM-01"),
                "Advisory check must report boat as unavailable");
        boolean doubleBookRescue = resourceGateway.reserveResources(planId2, regNumber, "TEAM-01");
        assertFalse(doubleBookRescue, "Double booking for another rescue mission must be refused");

        // 3. Double-booking check: supply delivery cannot assign this vehicle
        DeliveryVehicle vehicleInDb = deliveryVehicleRepository.findByRegistrationNumber(regNumber).orElseThrow();
        assertFalse(vehicleInDb.isAvailable(), "Boat reserved by rescue must have available=false in DB");
        assertFalse(deliveryFleetService.getAvailableVehicles().stream()
                        .anyMatch(v -> regNumber.equals(v.getRegistrationNumber())),
                "Boat reserved by rescue must not appear in supply available vehicles");

        // 4. Release and verify double booking prevention in reverse (supply locks, rescue rejected)
        resourceGateway.releaseResources(planId1, regNumber, "TEAM-01");
        assertTrue(deliveryVehicleRepository.findByRegistrationNumber(regNumber).orElseThrow().isAvailable(),
                "Vehicle released by rescue must be available in DB");

        // Now supply locks vehicle (marks unavailable)
        deliveryVehicleRepository.findByRegistrationNumber(regNumber).ifPresent(v -> {
            v.setAvailable(false);
            deliveryVehicleRepository.save(v);
        });

        // Rescue attempt must be refused
        assertFalse(resourceGateway.checkAvailability(regNumber, "TEAM-01"),
                "Rescue availability check must fail when vehicle is occupied by supply");
        boolean rescueLockFails = resourceGateway.reserveResources(planId2, regNumber, "TEAM-01");
        assertFalse(rescueLockFails, "Rescue cannot reserve vehicle occupied by supply");
    }

    @Test
    @DisplayName("Requirement 6.4: Release on completion restores vehicle availability to both modules")
    void testReleaseOnCompletionRestoresAvailability() {
        String regNumber = ("BOAT-REL-" + UUID.randomUUID().toString().substring(0, 8)).toUpperCase();
        RegisterVehicleRequestDTO regReq = new RegisterVehicleRequestDTO(
                regNumber,
                VehicleType.BOAT,
                "Release Test Vessel",
                12,
                0.4,
                true,
                "Vehicle lifecycle test"
        );
        deliveryFleetService.registerVehicle(regReq);

        String planId = "PLAN-CYCLE-" + UUID.randomUUID().toString().substring(0, 6);
        assertTrue(resourceGateway.reserveResources(planId, regNumber, "TEAM-01"));

        // Confirm locked in both modules
        assertFalse(deliveryVehicleRepository.findByRegistrationNumber(regNumber).orElseThrow().isAvailable());
        assertFalse(deliveryFleetService.getAvailableVehicles().stream().anyMatch(v -> regNumber.equals(v.getRegistrationNumber())));
        assertFalse(resourceGateway.getAvailableBoats().stream().anyMatch(b -> regNumber.equals(b.getBoatId())));

        // Release on completion / cancellation
        resourceGateway.releaseResources(planId, regNumber, "TEAM-01");

        // Verify restored in both modules
        assertTrue(deliveryVehicleRepository.findByRegistrationNumber(regNumber).orElseThrow().isAvailable(),
                "Vehicle must be available in DB after release");
        assertTrue(deliveryFleetService.getAvailableVehicles().stream().anyMatch(v -> regNumber.equals(v.getRegistrationNumber())),
                "Vehicle must reappear in supply available dropdown");
        assertTrue(resourceGateway.getAvailableBoats().stream().anyMatch(b -> regNumber.equals(b.getBoatId())),
                "Boat must reappear in rescue planning available boats");
    }
}

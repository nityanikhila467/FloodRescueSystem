package com.floodrescue.supply.service;

import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.dto.DeliveryVehicleResponseDTO;
import com.floodrescue.supply.dto.RegisterVehicleRequestDTO;
import com.floodrescue.supply.dto.UpdateVehicleRequestDTO;
import com.floodrescue.supply.repository.DeliveryPlanRepository;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DisplayName("Person 3: DeliveryFleetService Tests")
class DeliveryFleetServiceTest {

    @Autowired
    private DeliveryFleetService deliveryFleetService;

    @Autowired
    private DeliveryVehicleRepository deliveryVehicleRepository;

    @Autowired
    private DeliveryPlanRepository deliveryPlanRepository;

    @BeforeEach
    void setUp() {
        cleanup();
    }

    @AfterEach
    void tearDown() {
        cleanup();
    }

    private void cleanup() {
        deliveryPlanRepository.findAll().forEach(p -> {
            p.setAssignedVehicle(null);
            deliveryPlanRepository.save(p);
        });
        deliveryVehicleRepository.deleteAll();
    }

    @Test
    @DisplayName("Fleet: Register valid vehicle successfully")
    void testRegisterVehicleSuccess() {
        RegisterVehicleRequestDTO request = new RegisterVehicleRequestDTO(
                "TRK-001", VehicleType.MEDIUM_TRUCK, 3500.0, 12.0, "Medium Cargo Truck");

        DeliveryVehicleResponseDTO result = deliveryFleetService.registerVehicle(request);

        assertNotNull(result.getVehicleId());
        assertEquals("TRK-001", result.getRegistrationNumber());
        assertEquals(VehicleType.MEDIUM_TRUCK, result.getVehicleType());
        assertEquals(3500.0, result.getMaxCargoWeightKg());
        assertEquals(12.0, result.getMaxCargoVolumeM3());
        assertTrue(result.isActive());
        assertTrue(result.isAvailable());
    }

    @Test
    @DisplayName("Fleet: Reject duplicate registration number")
    void testRejectDuplicateRegistrationNumber() {
        RegisterVehicleRequestDTO req1 = new RegisterVehicleRequestDTO(
                "VAN-101", VehicleType.LIGHT_VAN, 1000.0, 4.0, "Van 1");
        deliveryFleetService.registerVehicle(req1);

        RegisterVehicleRequestDTO req2 = new RegisterVehicleRequestDTO(
                "van-101", VehicleType.LIGHT_VAN, 1200.0, 5.0, "Duplicate Van");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                deliveryFleetService.registerVehicle(req2));

        assertTrue(ex.getMessage().contains("already exists"));
    }

    @Test
    @DisplayName("Fleet: Validate vehicle capacities (reject non-positive or invalid weight/volume)")
    void testValidateVehicleCapacities() {
        // Zero weight
        assertThrows(IllegalArgumentException.class, () ->
                deliveryFleetService.registerVehicle(new RegisterVehicleRequestDTO(
                        "ERR-1", VehicleType.LIGHT_VAN, 0.0, 5.0, "Zero weight")));

        // Negative weight
        assertThrows(IllegalArgumentException.class, () ->
                deliveryFleetService.registerVehicle(new RegisterVehicleRequestDTO(
                        "ERR-2", VehicleType.LIGHT_VAN, -500.0, 5.0, "Negative weight")));

        // Zero volume
        assertThrows(IllegalArgumentException.class, () ->
                deliveryFleetService.registerVehicle(new RegisterVehicleRequestDTO(
                        "ERR-3", VehicleType.LIGHT_VAN, 1000.0, 0.0, "Zero volume")));

        // Negative volume
        assertThrows(IllegalArgumentException.class, () ->
                deliveryFleetService.registerVehicle(new RegisterVehicleRequestDTO(
                        "ERR-4", VehicleType.LIGHT_VAN, 1000.0, -2.5, "Negative volume")));

        // Blank registration
        assertThrows(IllegalArgumentException.class, () ->
                deliveryFleetService.registerVehicle(new RegisterVehicleRequestDTO(
                        "   ", VehicleType.LIGHT_VAN, 1000.0, 5.0, "Blank Reg")));
    }

    @Test
    @DisplayName("Fleet: List available and inactive vehicles correctly")
    void testListAvailableAndInactiveVehicles() {
        DeliveryVehicleResponseDTO v1 = deliveryFleetService.registerVehicle(new RegisterVehicleRequestDTO(
                "FLEET-1", VehicleType.LIGHT_VAN, 1000.0, 4.0, "Active Available"));
        DeliveryVehicleResponseDTO v2 = deliveryFleetService.registerVehicle(new RegisterVehicleRequestDTO(
                "FLEET-2", VehicleType.MEDIUM_TRUCK, 3000.0, 10.0, "To be marked unavailable"));
        DeliveryVehicleResponseDTO v3 = deliveryFleetService.registerVehicle(new RegisterVehicleRequestDTO(
                "FLEET-3", VehicleType.HEAVY_CARGO_TRUCK, 8000.0, 25.0, "To be deactivated"));

        deliveryFleetService.setVehicleAvailability(v2.getVehicleId(), false);
        deliveryFleetService.setVehicleActiveStatus(v3.getVehicleId(), false);

        List<DeliveryVehicleResponseDTO> all = deliveryFleetService.getAllVehicles();
        assertEquals(3, all.size());

        List<DeliveryVehicleResponseDTO> available = deliveryFleetService.getAvailableVehicles();
        assertEquals(1, available.size());
        assertEquals("FLEET-1", available.get(0).getRegistrationNumber());
    }

    @Test
    @DisplayName("Fleet: Activate and deactivate vehicles with availability safeguards")
    void testActivateAndDeactivateVehicle() {
        DeliveryVehicleResponseDTO v = deliveryFleetService.registerVehicle(new RegisterVehicleRequestDTO(
                "DEACT-1", VehicleType.LIGHT_VAN, 1000.0, 4.0, "Van"));

        assertTrue(v.isActive());
        assertTrue(v.isAvailable());

        // Deactivating vehicle automatically sets available to false
        DeliveryVehicleResponseDTO deactivated = deliveryFleetService.setVehicleActiveStatus(v.getVehicleId(), false);
        assertFalse(deactivated.isActive());
        assertFalse(deactivated.isAvailable());

        // Attempting to set an inactive vehicle as available must fail
        assertThrows(IllegalStateException.class, () ->
                deliveryFleetService.setVehicleAvailability(v.getVehicleId(), true));

        // Re-activating vehicle
        DeliveryVehicleResponseDTO reactivated = deliveryFleetService.setVehicleActiveStatus(v.getVehicleId(), true);
        assertTrue(reactivated.isActive());

        // Now availability can be updated
        DeliveryVehicleResponseDTO availableAgain = deliveryFleetService.setVehicleAvailability(v.getVehicleId(), true);
        assertTrue(availableAgain.isAvailable());
    }

    @Test
    @DisplayName("Fleet: Update vehicle specifications safely")
    void testUpdateVehicle() {
        DeliveryVehicleResponseDTO v = deliveryFleetService.registerVehicle(new RegisterVehicleRequestDTO(
                "UPD-01", VehicleType.LIGHT_VAN, 1000.0, 4.0, "Old description"));

        UpdateVehicleRequestDTO updateReq = new UpdateVehicleRequestDTO(
                VehicleType.MEDIUM_TRUCK, 2500.0, 8.5, "Upgraded medium truck");

        DeliveryVehicleResponseDTO updated = deliveryFleetService.updateVehicle(v.getVehicleId(), updateReq);

        assertEquals(VehicleType.MEDIUM_TRUCK, updated.getVehicleType());
        assertEquals(2500.0, updated.getMaxCargoWeightKg());
        assertEquals(8.5, updated.getMaxCargoVolumeM3());
        assertEquals("Upgraded medium truck", updated.getDescription());
    }
}


package com.floodrescue.rescue.gateway;

import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;
import com.floodrescue.rescue.gateway.mock.MockResourceGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 2 & 3: MockResourceGateway Two-Phase Reservation & Release Tests")
class MockResourceGatewayTest {

    private MockResourceGateway gateway;

    @BeforeEach
    void setUp() {
        gateway = new MockResourceGateway();
    }

    @Test
    @DisplayName("All demo resources carry [DEMO DATA] labels")
    void testDemoDataLabels() {
        List<BoatResource> boats = gateway.getAllBoats();
        assertFalse(boats.isEmpty());
        for (BoatResource b : boats) {
            assertTrue(b.getName().contains("[DEMO DATA]"), "Boat name must contain [DEMO DATA]");
        }

        List<RescueTeamResource> teams = gateway.getAllTeams();
        assertFalse(teams.isEmpty());
        for (RescueTeamResource t : teams) {
            assertTrue(t.getName().contains("[DEMO DATA]"), "Team name must contain [DEMO DATA]");
        }
    }

    @Test
    @DisplayName("Two-phase reservation: advisory check -> atomic lock -> conflict rejection -> release")
    void testTwoPhaseReservationLifecycle() {
        String boatId = "BOAT-01";
        String teamId = "TEAM-01";

        // 1. Advisory availability check
        assertTrue(gateway.checkAvailability(boatId, teamId));

        // 2. Plan A successfully locks reservation
        boolean reservedA = gateway.reserveResources("PLAN-A", boatId, teamId);
        assertTrue(reservedA);

        // 3. Resource now marked unavailable
        assertFalse(gateway.checkAvailability(boatId, teamId));

        // 4. Plan B attempting to reserve same resources is rejected (concurrency protection)
        boolean reservedB = gateway.reserveResources("PLAN-B", boatId, teamId);
        assertFalse(reservedB);

        // 5. Idempotent retry by Plan A succeeds
        boolean retryA = gateway.reserveResources("PLAN-A", boatId, teamId);
        assertTrue(retryA);

        // 6. Release resources
        gateway.releaseResources("PLAN-A", boatId, teamId);
        assertTrue(gateway.checkAvailability(boatId, teamId));

        // 7. Plan B can now reserve
        boolean reservedBAfterRelease = gateway.reserveResources("PLAN-B", boatId, teamId);
        assertTrue(reservedBAfterRelease);
    }
}


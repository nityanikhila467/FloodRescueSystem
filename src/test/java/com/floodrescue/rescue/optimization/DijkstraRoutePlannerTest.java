package com.floodrescue.rescue.optimization;

import com.floodrescue.rescue.domain.value.RouteSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 2 & 3: DijkstraRoutePlanner Graph & Shortest Path Tests")
class DijkstraRoutePlannerTest {

    private DijkstraRoutePlanner router;

    @BeforeEach
    void setUp() {
        router = new DijkstraRoutePlanner();
    }

    @Test
    @DisplayName("Direct path computed: Zone A (Zone 1) to Shelter 1 via Z1-SH1")
    void testDirectRouteCalculation() {
        RouteSummary route = router.calculateRoute(1, "SHELTER-1", Collections.emptySet());

        assertFalse(route.isBlocked());
        assertEquals(2.0, route.getDistanceKm(), 0.01);
        assertEquals(6.0, route.getEstimatedTravelTimeMinutes(), 0.01);
        assertEquals(2, route.getWaypoints().size());
        assertEquals("ZONE_1", route.getWaypoints().get(0));
        assertEquals("SHELTER-1", route.getWaypoints().get(1));
    }

    @Test
    @DisplayName("Shortest path through intermediate zone: Zone 4 to Shelter 1")
    void testMultiHopShortestPath() {
        RouteSummary route = router.calculateRoute(4, "SHELTER-1", Collections.emptySet());

        assertFalse(route.isBlocked());
        assertTrue(route.getDistanceKm() > 0.0);
        assertTrue(route.getEstimatedTravelTimeMinutes() > 0.0);
        assertTrue(route.getWaypoints().size() >= 3);
        assertEquals("ZONE_4", route.getWaypoints().get(0));
        assertEquals("SHELTER-1", route.getWaypoints().get(route.getWaypoints().size() - 1));
    }

    @Test
    @DisplayName("Blocked edge is strictly excluded and algorithm routes around it")
    void testRoutingAroundBlockedEdge() {
        // Block direct edge Z1-SH1 (2.0 km)
        Set<String> blocked = new HashSet<>();
        blocked.add("Z1-SH1");

        RouteSummary route = router.calculateRoute(1, "SHELTER-1", blocked);

        assertFalse(route.isBlocked(), "Alternative path through Zone 2 should be discovered");
        // Must go ZONE_1 -> ZONE_2 (3.2 km) -> SHELTER-1 (3.8 km) = 7.0 km
        assertEquals(7.0, route.getDistanceKm(), 0.01);
        assertTrue(route.getWaypoints().contains("ZONE_2"));
    }

    @Test
    @DisplayName("Completely severed network returns explicit blocked RouteSummary")
    void testCompletelyBlockedRoute() {
        // Block both connectors to SHELTER-1 (Z1-SH1 and Z2-SH1)
        Set<String> blocked = new HashSet<>();
        blocked.add("Z1-SH1");
        blocked.add("Z2-SH1");

        RouteSummary route = router.calculateRoute(1, "SHELTER-1", blocked);

        assertTrue(route.isBlocked());
        assertTrue(route.getBlockageReason().contains("No navigable waterway corridor exists"));
    }

    @Test
    @DisplayName("SHELTER-4 (East Bay Community Center) is navigable from Zone 3 via direct connector Z3-SH4")
    void testShelter4DirectRoutingFromZone3() {
        RouteSummary route = router.calculateRoute(3, "SHELTER-4", Collections.emptySet());

        assertFalse(route.isBlocked(), "SHELTER-4 must have a valid route in the waterway graph");
        assertEquals(2.8, route.getDistanceKm(), 0.01);
        assertEquals(8.0, route.getEstimatedTravelTimeMinutes(), 0.01);
        assertEquals(List.of("ZONE_3", "SHELTER-4"), route.getWaypoints());
    }

    @Test
    @DisplayName("SHELTER-4 is reachable from Zone 1 via intermediate zones")
    void testShelter4MultiHopFromZone1() {
        RouteSummary route = router.calculateRoute(1, "SHELTER-4", Collections.emptySet());

        assertFalse(route.isBlocked());
        assertEquals("ZONE_1", route.getWaypoints().get(0));
        assertEquals("SHELTER-4", route.getWaypoints().get(route.getWaypoints().size() - 1));
        // ZONE_1 -> ZONE_3 (5.0 km) -> SHELTER-4 (2.8 km) = 7.8 km
        assertEquals(7.8, route.getDistanceKm(), 0.01);
    }

    @Test
    @DisplayName("SHELTER-4 detours when direct connector Z3-SH4 is blocked")
    void testShelter4DetourAroundBlockedConnector() {
        Set<String> blocked = new HashSet<>();
        blocked.add("Z3-SH4");

        RouteSummary route = router.calculateRoute(3, "SHELTER-4", blocked);

        assertFalse(route.isBlocked(), "Route should detour via Zone 4 or Zone 2");
        assertEquals("ZONE_3", route.getWaypoints().get(0));
        assertEquals("SHELTER-4", route.getWaypoints().get(route.getWaypoints().size() - 1));
        // Zone 3 -> Zone 4 (7.0 km) -> SHELTER-4 (4.2 km) = 11.2 km
        assertEquals(11.2, route.getDistanceKm(), 0.01);
    }
}


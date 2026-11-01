package com.floodrescue.supply.service;

import com.floodrescue.supply.dto.RoadNetworkDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@DisplayName("Person 3: RoadNetworkService Tests")
class RoadNetworkServiceTest {

    @Autowired
    private RoadNetworkService roadNetworkService;

    @BeforeEach
    void setUp() {
        roadNetworkService.resetRoadNetwork();
    }

    @Test
    @DisplayName("Road Network: Valid shortest path calculation between canonical zones")
    void testFindValidShortestPath() {
        // Direct link between Zone A and Zone B: Highway 1 (12.5 km, 18.0 mins)
        RoadNetworkService.PathResult path = roadNetworkService.findShortestPath("Zone A", "Zone B");

        assertTrue(path.reachable());
        assertEquals(2, path.nodeSequence().size());
        assertEquals("Zone A", path.nodeSequence().get(0));
        assertEquals("Zone B", path.nodeSequence().get(1));
        assertEquals(12.5, path.totalDistanceKm(), 0.01);
        assertEquals(18.0, path.totalTravelTimeMinutes(), 0.01);
        assertFalse(path.roadSegments().isEmpty());
        assertTrue(path.roadSegments().get(0).contains("Highway 1"));
    }

    @Test
    @DisplayName("Road Network: Multi-hop path calculation across network")
    void testMultiHopShortestPath() {
        // Path from Zone A to Zone D:
        // Option 1: Zone A -> Zone B -> Zone D: 18 + 22 = 40 mins (12.5 + 14 = 26.5 km)
        // Option 2: Zone A -> Zone D direct (Hillcrest pass): 40 mins (26.0 km)
        RoadNetworkService.PathResult path = roadNetworkService.findShortestPath("Zone A", "Zone D");

        assertTrue(path.reachable());
        assertTrue(path.totalTravelTimeMinutes() <= 40.0);
        assertEquals("Zone A", path.nodeSequence().get(0));
        assertEquals("Zone D", path.nodeSequence().get(path.nodeSequence().size() - 1));
    }

    @Test
    @DisplayName("Road Network: Find alternate route when primary road is blocked")
    void testFindAlternateRouteWhenRoadBlocked() {
        // Normal shortest route from Zone B to Zone C is East Ring Expressway (10.0 km, 15.0 mins)
        RoadNetworkService.PathResult normalPath = roadNetworkService.findShortestPath("Zone B", "Zone C");
        assertTrue(normalPath.reachable());
        assertEquals(15.0, normalPath.totalTravelTimeMinutes());

        // Block the direct link between Zone B and Zone C
        roadNetworkService.blockRoad("Zone B", "Zone C", "Severe flood inundation on East Ring Expressway");
        assertTrue(roadNetworkService.isEdgeBlocked("Zone B", "Zone C"));

        // Algorithm must divert to alternate route:
        // Alternate route: Zone B -> Zone A -> Zone C (18.0 + 30.0 = 48.0 mins)
        // Or Zone B -> Zone D -> Zone C (22.0 + 35.0 = 57.0 mins)
        RoadNetworkService.PathResult alternatePath = roadNetworkService.findShortestPath("Zone B", "Zone C");

        assertTrue(alternatePath.reachable(), "Alternate route must be found");
        assertTrue(alternatePath.totalTravelTimeMinutes() > 15.0, "Detour takes longer than direct link");
        assertEquals("Zone B", alternatePath.nodeSequence().get(0));
        assertEquals("Zone C", alternatePath.nodeSequence().get(alternatePath.nodeSequence().size() - 1));
        assertFalse(alternatePath.nodeSequence().contains("East Ring Expressway"));

        // Unblock road and verify direct route is restored
        roadNetworkService.unblockRoad("Zone B", "Zone C");
        assertFalse(roadNetworkService.isEdgeBlocked("Zone B", "Zone C"));

        RoadNetworkService.PathResult restoredPath = roadNetworkService.findShortestPath("Zone B", "Zone C");
        assertEquals(15.0, restoredPath.totalTravelTimeMinutes());
    }

    @Test
    @DisplayName("Road Network: Detect completely unreachable destinations when all routes are blocked")
    void testDetectUnreachableDestinationWhenAllRoadsBlocked() {
        // Block all roads connecting to Zone D:
        // Zone D connects to Zone B, Zone C, and Zone A
        roadNetworkService.blockRoad("Zone B", "Zone D", "Flooded bridge");
        roadNetworkService.blockRoad("Zone C", "Zone D", "Landslide debris");
        roadNetworkService.blockRoad("Zone A", "Zone D", "Collapsed mountain pass");

        RoadNetworkService.PathResult unreachablePath = roadNetworkService.findShortestPath("Zone A", "Zone D");

        assertFalse(unreachablePath.reachable(), "Destination must be detected as unreachable");
        assertNotNull(unreachablePath.errorMessage());
        assertTrue(unreachablePath.errorMessage().contains("No overland road route exists"));
        assertTrue(unreachablePath.errorMessage().contains("impassable") || unreachablePath.errorMessage().contains("blocked"));
    }

    @Test
    @DisplayName("Road Network: Register and route to external depot location")
    void testRegisterAndRouteToExternalDepot() {
        String depotName = "Northern Relief Warehouse";
        roadNetworkService.registerLocationIfAbsent(depotName, "Zone A");

        RoadNetworkService.PathResult path = roadNetworkService.findShortestPath(depotName, "Zone B");
        assertTrue(path.reachable());
        assertEquals(depotName, path.nodeSequence().get(0));
        assertEquals("Zone A", path.nodeSequence().get(1));
        assertEquals("Zone B", path.nodeSequence().get(2));
    }

    @Test
    @DisplayName("Road Network: Topology confirmation that network uses simulated land roads, not waterways")
    void testSimulatedRoadNetworkDisclaimerAndSeparation() {
        RoadNetworkDTO network = roadNetworkService.getRoadNetwork();

        assertNotNull(network.getSimulationDisclaimer());
        assertTrue(network.getSimulationDisclaimer().contains("DEMO SIMULATION"));
        assertTrue(network.getSimulationDisclaimer().contains("simulated land models"));

        // Confirm standard land road names are present
        assertTrue(network.getEdges().stream().anyMatch(e -> e.getRoadName().contains("Highway 1")));
        assertTrue(network.getEdges().stream().anyMatch(e -> e.getRoadName().contains("Boulevard") || e.getRoadName().contains("Expressway")));

        // Confirm zero waterway terms from Person 2
        assertFalse(network.getEdges().stream().anyMatch(e -> e.getRoadName().contains("Canal") || e.getRoadName().contains("River Crossing")));
    }
}


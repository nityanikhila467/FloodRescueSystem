package com.floodrescue.rescue.optimization;

import com.floodrescue.model.enums.Severity;
import com.floodrescue.rescue.domain.enums.ConstraintFailureType;
import com.floodrescue.rescue.domain.model.RescueAssessment;
import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.domain.model.Shelter;
import com.floodrescue.rescue.domain.value.AccessCondition;
import com.floodrescue.rescue.domain.value.WaterCondition;
import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 4: RescuePlanOptimizer Feasibility, Scoring, 28/48-Person, and No-Feasible-Plan Tests")
class RescuePlanOptimizerTest {

    private DefaultRescuePlanOptimizer optimizer;
    private DijkstraRoutePlanner router;

    @BeforeEach
    void setUp() {
        optimizer = new DefaultRescuePlanOptimizer();
        router = new DijkstraRoutePlanner();
    }

    private BoatResource createBoat(String id, String name, int capacity, boolean swift, List<String> gear) {
        return new BoatResource(id, name, "STANDARD", capacity, 20.0, 0.4, swift, gear, true);
    }

    private RescueTeamResource createTeam(String id, String name, List<String> certs) {
        return new RescueTeamResource(id, name, 4, certs, "Zone A", true);
    }

    private Shelter createShelter(String id, String name, int capacity, int occupied, boolean open, boolean medical) {
        return new Shelter(id, name, 1, "Address", capacity, occupied, 0, open, medical);
    }

    @Test
    @DisplayName("28-person scenario: 28 evacuees with 14-capacity boat produces valid 2-trip plan")
    void testTwentyEightPersonScenarioProducesMultiTripPlan() {
        RescueAssessment assessment = new RescueAssessment(
                1L, 100L, 1,
                28, 0, 8, 4, 0, 0,
                new WaterCondition(1.5, "MODERATE", "STABLE"),
                AccessCondition.unknown(),
                true, LocalDateTime.now(), "28 individuals stranded"
        );

        List<BoatResource> boats = List.of(
                createBoat("BOAT-14", "Rescue RIB-14", 14, false, List.of("LIFE_JACKETS"))
        );
        List<RescueTeamResource> teams = List.of(
                createTeam("TEAM-01", "Evac Unit", List.of("EVACUATION_TRANSPORT"))
        );
        List<Shelter> shelters = List.of(
                createShelter("SHELTER-1", "Civic Arena", 100, 20, true, false)
        );

        OptimizationResult result = optimizer.optimize(
                assessment, Severity.HIGH, boats, teams, shelters, router, Collections.emptySet()
        );

        assertTrue(result.isFeasible(), "28-person scenario must find a feasible plan");
        assertTrue(result.getRecommendedPlan().isPresent());

        RescuePlan plan = result.getRecommendedPlan().get();
        assertEquals("BOAT-14", plan.getBoatId());
        assertEquals(2, plan.getTripSchedule().getTotalTrips(), "Must calculate exactly 2 trips for 28 people on 14-capacity boat");
        assertEquals(14, plan.getTripSchedule().getPeoplePerStandardTrip());
        assertEquals(14, plan.getTripSchedule().getFinalTripPeople());
        assertTrue(plan.getSelectionReason().contains("2 trip(s)"));
    }

    @Test
    @DisplayName("48-person scenario: 48 evacuees with largest 30-capacity boat produces valid multi-trip plan")
    void testFortyEightPersonScenarioProducesMultiTripPlan() {
        RescueAssessment assessment = new RescueAssessment(
                2L, 200L, 1,
                48, 0, 12, 10, 0, 0,
                new WaterCondition(1.8, "MODERATE", "RISING"),
                AccessCondition.unknown(),
                true, LocalDateTime.now(), "48 individuals in church hall"
        );

        List<BoatResource> boats = List.of(
                createBoat("BOAT-SMALL", "Small Skiff", 8, false, List.of("LIFE_JACKETS")),
                createBoat("BOAT-LARGE", "Transport Barge-30", 30, false, List.of("LIFE_JACKETS"))
        );
        List<RescueTeamResource> teams = List.of(
                createTeam("TEAM-01", "Transport Unit", List.of("EVACUATION_TRANSPORT"))
        );
        List<Shelter> shelters = List.of(
                createShelter("SHELTER-1", "Civic Arena", 200, 50, true, false)
        );

        OptimizationResult result = optimizer.optimize(
                assessment, Severity.HIGH, boats, teams, shelters, router, Collections.emptySet()
        );

        assertTrue(result.isFeasible(), "48-person scenario must produce a valid plan, not fail");
        assertTrue(result.getRecommendedPlan().isPresent());

        RescuePlan plan = result.getRecommendedPlan().get();
        assertEquals("BOAT-LARGE", plan.getBoatId(), "Optimizer should recommend the 30-capacity barge over the 8-person skiff");
        assertEquals(2, plan.getTripSchedule().getTotalTrips(), "ceil(48 / 30) = 2 trips");
        assertEquals(30, plan.getTripSchedule().getPeoplePerStandardTrip());
        assertEquals(18, plan.getTripSchedule().getFinalTripPeople());
        assertTrue(plan.getTripSchedule().getEstimatedTotalTimeMinutes() > 0);
    }

    @Test
    @DisplayName("No-feasible-plan scenario: All shelters full returns explicit failure with specific constraint reasons")
    void testNoFeasiblePlanWhenSheltersFull() {
        RescueAssessment assessment = new RescueAssessment(
                3L, 300L, 1,
                30, 0, 0, 0, 0, 0,
                new WaterCondition(1.5, "MODERATE", "STABLE"),
                AccessCondition.unknown(),
                true, LocalDateTime.now(), "30 people"
        );

        List<BoatResource> boats = List.of(
                createBoat("BOAT-01", "Barge", 35, false, List.of("LIFE_JACKETS"))
        );
        List<RescueTeamResource> teams = List.of(
                createTeam("TEAM-01", "Team A", List.of("EVACUATION_TRANSPORT"))
        );
        // All shelters are completely full
        List<Shelter> shelters = List.of(
                createShelter("SHELTER-1", "Full Arena", 100, 100, true, false),
                createShelter("SHELTER-2", "Full Gym", 50, 50, true, false)
        );

        OptimizationResult result = optimizer.optimize(
                assessment, Severity.MEDIUM, boats, teams, shelters, router, Collections.emptySet()
        );

        assertFalse(result.isFeasible(), "Must report no-feasible-plan when all destinations cannot accommodate evacuees");
        assertTrue(result.getRecommendedPlan().isEmpty());
        assertFalse(result.getRejectedPlans().isEmpty());

        for (RescuePlan rejected : result.getRejectedPlans()) {
            assertTrue(rejected.getFailedConstraints().contains(ConstraintFailureType.SHELTER_FULL_OR_CLOSED));
            assertTrue(rejected.getRejectionReason().contains("insufficient capacity") || rejected.getRejectionReason().contains("closed"));
        }

        assertTrue(result.getNoFeasiblePlanExplanation().contains("All candidate plans failed safety constraints"));
    }

    @Test
    @DisplayName("No-feasible-plan scenario: Route network completely severed")
    void testNoFeasiblePlanWhenRouteBlocked() {
        RescueAssessment assessment = new RescueAssessment(
                4L, 400L, 1,
                10, 0, 0, 0, 0, 0,
                new WaterCondition(1.5, "MODERATE", "STABLE"),
                AccessCondition.unknown(),
                true, LocalDateTime.now(), "10 people"
        );

        List<BoatResource> boats = List.of(createBoat("BOAT-01", "RIB", 14, true, List.of("LIFE_JACKETS")));
        List<RescueTeamResource> teams = List.of(createTeam("TEAM-01", "Team A", List.of("SWIFT_WATER_RESCUE")));
        List<Shelter> shelters = List.of(createShelter("SHELTER-1", "Arena", 200, 20, true, true));

        // Block all waterways leading into SHELTER-1
        Set<String> blockedPassages = Set.of("Z1-SH1", "Z2-SH1");

        OptimizationResult result = optimizer.optimize(
                assessment, Severity.CRITICAL, boats, teams, shelters, router, blockedPassages
        );

        assertFalse(result.isFeasible());
        assertTrue(result.getNoFeasiblePlanExplanation().contains("impassable") ||
                result.getNoFeasiblePlanExplanation().contains("ROUTE_BLOCKED"));
    }

    @Test
    @DisplayName("Hard constraint rejects boat unsuitable for rapid currents")
    void testHardConstraintRejectsNonSwiftBoatInCurrents() {
        RescueAssessment assessment = new RescueAssessment(
                5L, 500L, 1,
                10, 0, 0, 0, 0, 0,
                new WaterCondition(2.8, "RAPID", "RISING"), // dangerous rapid water
                AccessCondition.unknown(),
                true, LocalDateTime.now(), "High water"
        );

        BoatResource calmBoat = createBoat("BOAT-CALM", "Flat-Bottom Calm", 20, false, List.of("LIFE_JACKETS"));
        BoatResource swiftBoat = createBoat("BOAT-SWIFT", "Zodiac Swift", 12, true, List.of("LIFE_JACKETS"));

        List<RescueTeamResource> teams = List.of(createTeam("TEAM-SWIFT", "Swift Force", List.of("SWIFT_WATER_RESCUE")));
        List<Shelter> shelters = List.of(createShelter("SHELTER-1", "Arena", 200, 20, true, true));

        OptimizationResult result = optimizer.optimize(
                assessment, Severity.CRITICAL, List.of(calmBoat, swiftBoat), teams, shelters, router, Collections.emptySet()
        );

        assertTrue(result.isFeasible());
        assertEquals("BOAT-SWIFT", result.getRecommendedPlan().get().getBoatId(), "Swift-water certified boat must be selected");

        // Verify calm boat was rejected with specific constraint
        RescuePlan rejected = result.getRejectedPlans().stream()
                .filter(p -> "BOAT-CALM".equals(p.getBoatId()))
                .findFirst()
                .orElseThrow();

        assertTrue(rejected.getFailedConstraints().contains(ConstraintFailureType.BOAT_UNSUITABLE_FOR_WATER));
        assertTrue(rejected.getRejectionReason().contains("rapid/torrential"));
    }

    @Test
    @DisplayName("Explainability: Every feasible plan carries reasons for selection")
    void testExplainabilityOnFeasiblePlan() {
        RescueAssessment assessment = new RescueAssessment(
                6L, 600L, 1,
                5, 0, 0, 0, 0, 0,
                new WaterCondition(1.0, "MODERATE", "STABLE"),
                AccessCondition.unknown(),
                true, LocalDateTime.now(), "5 people"
        );

        List<BoatResource> boats = List.of(createBoat("BOAT-01", "Zodiac", 8, true, List.of("LIFE_JACKETS")));
        List<RescueTeamResource> teams = List.of(createTeam("TEAM-01", "Alpha", List.of("SWIFT_WATER_RESCUE")));
        List<Shelter> shelters = List.of(createShelter("SHELTER-1", "Arena", 200, 10, true, true));

        OptimizationResult result = optimizer.optimize(
                assessment, Severity.HIGH, boats, teams, shelters, router, Collections.emptySet()
        );

        assertTrue(result.isFeasible());
        RescuePlan plan = result.getRecommendedPlan().get();
        assertNotNull(plan.getSelectionReason());
        assertFalse(plan.getSelectionReason().isBlank());
        assertTrue(plan.getSelectionReason().contains("Zodiac"));
        assertTrue(plan.getSelectionReason().contains("Total Response Time"));
    }
}


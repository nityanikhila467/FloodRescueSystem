package com.floodrescue.rescue.domain;

import com.floodrescue.rescue.domain.enums.PlanStatus;
import com.floodrescue.rescue.domain.model.RescuePlan;
import com.floodrescue.rescue.domain.value.PlanScore;
import com.floodrescue.rescue.domain.value.RouteSummary;
import com.floodrescue.rescue.domain.value.TripSchedule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 2 & 3: RescuePlan Domain Model & Transition Tests")
class RescuePlanTest {

    private RescuePlan createFeasiblePlan(String planId) {
        return new RescuePlan(
                planId, 100L, 1L,
                "BOAT-01", "Zodiac Swift", 6,
                "TEAM-01", "Swift Alpha", Collections.singletonList("LIFE_JACKETS"),
                "SHELTER-1", "North Civic",
                new RouteSummary("ZONE_1", "SHELTER-1", 4.0, 12.0, Collections.emptyList(), false, null),
                new TripSchedule(1, 6, 6, 12.0),
                12.0, true, Collections.emptyList(),
                PlanScore.of(12.0, 1, 4.0, 0.8, 1.0),
                "Recommended: lowest response time", "", PlanStatus.FEASIBLE
        );
    }

    @Test
    @DisplayName("Feasible plan transitions to APPROVED upon operator approval")
    void testApproveFeasiblePlan() {
        RescuePlan plan = createFeasiblePlan("PLAN-01");
        assertEquals(PlanStatus.FEASIBLE, plan.getStatus());

        plan.approve("DISPATCH_OFFICER_A");
        assertEquals(PlanStatus.APPROVED, plan.getStatus());
        assertTrue(plan.isApproved());
        assertEquals("DISPATCH_OFFICER_A", plan.getApprovedBy());
        assertNotNull(plan.getApprovedAt());
    }

    @Test
    @DisplayName("Idempotent approval does not throw or corrupt state")
    void testIdempotentApproval() {
        RescuePlan plan = createFeasiblePlan("PLAN-02");
        plan.approve("OFFICER_1");
        plan.approve("OFFICER_1");
        assertEquals(PlanStatus.APPROVED, plan.getStatus());
    }

    @Test
    @DisplayName("Infeasible / rejected plan cannot be approved")
    void testRejectedPlanCannotBeApproved() {
        RescuePlan plan = new RescuePlan(
                "PLAN-03", 100L, 1L,
                "BOAT-01", "Zodiac Swift", 6,
                "TEAM-01", "Swift Alpha", Collections.emptyList(),
                "SHELTER-1", "North Civic",
                null, null, 0.0, false,
                Collections.emptyList(), null, "", "Shelter is full", PlanStatus.REJECTED
        );

        assertThrows(IllegalStateException.class, () -> plan.approve("OFFICER_1"));
    }

    @Test
    @DisplayName("Approved plan cannot be rejected directly")
    void testApprovedPlanCannotBeRejected() {
        RescuePlan plan = createFeasiblePlan("PLAN-04");
        plan.approve("OFFICER_1");
        assertThrows(IllegalStateException.class, () -> plan.reject("Too slow"));
    }

    @Test
    @DisplayName("Approved plan can be expired when conditions change")
    void testApprovedPlanCanBeExpired() {
        RescuePlan plan = createFeasiblePlan("PLAN-05");
        plan.approve("OFFICER_1");
        plan.expire("Route blocked by downed power line");

        assertEquals(PlanStatus.EXPIRED, plan.getStatus());
        assertEquals("Route blocked by downed power line", plan.getExpirationReason());
        assertNotNull(plan.getExpiredAt());
    }
}


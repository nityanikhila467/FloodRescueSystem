package com.floodrescue.rescue.domain;

import com.floodrescue.rescue.domain.enums.MissionStage;
import com.floodrescue.rescue.domain.enums.MissionStatus;
import com.floodrescue.rescue.domain.model.RescueMission;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 2 & 3: RescueMission Lifecycle & Stage State Machine Tests")
class RescueMissionTest {

    @Test
    @DisplayName("Mission starts in PLANNED status at PLAN_APPROVED stage")
    void testInitialMissionState() {
        RescueMission mission = new RescueMission("MSN-100", "PLAN-01", 50L, "CORR-50");

        assertEquals(MissionStatus.PLANNED, mission.getStatus());
        assertEquals(MissionStage.PLAN_APPROVED, mission.getCurrentStage());
        assertFalse(mission.isTerminal());
        assertTrue(mission.getStageTimestamps().containsKey(MissionStage.PLAN_APPROVED));
    }

    @Test
    @DisplayName("Valid stage progression moves through all operational milestones to COMPLETED")
    void testStageProgression() {
        RescueMission mission = new RescueMission("MSN-101", "PLAN-01", 50L, "CORR-50");

        // 1. Dispatch
        mission.dispatch("DISPATCHER_1");
        assertEquals(MissionStatus.DISPATCHED, mission.getStatus());
        assertEquals(MissionStage.DISPATCHED, mission.getCurrentStage());

        // 2. On scene
        mission.arriveAtScene("TEAM_LEAD");
        assertEquals(MissionStatus.IN_PROGRESS, mission.getStatus());
        assertEquals(MissionStage.ARRIVED_AT_SCENE, mission.getCurrentStage());

        // 3. Start evac
        mission.startEvacuation("TEAM_LEAD");
        assertEquals(MissionStage.EVACUATION_STARTED, mission.getCurrentStage());

        // 4. Arrive shelter
        mission.arriveAtShelter("BOAT_CAPTAIN");
        assertEquals(MissionStage.ARRIVED_AT_SHELTER, mission.getCurrentStage());

        // 5. Confirm completion
        mission.confirmCompletion("INCIDENT_COMMAND");
        assertEquals(MissionStatus.COMPLETED, mission.getStatus());
        assertEquals(MissionStage.COMPLETION_CONFIRMED, mission.getCurrentStage());
        assertTrue(mission.isTerminal());
        assertNotNull(mission.getCompletedAt());
    }

    @Test
    @DisplayName("Mission can be blocked and resumed cleanly")
    void testBlockAndResume() {
        RescueMission mission = new RescueMission("MSN-102", "PLAN-01", 50L, "CORR-50");
        mission.dispatch("DISPATCHER");
        mission.arriveAtScene("TEAM_LEAD");

        mission.block("Severe debris in channel", "OPERATOR");
        assertEquals(MissionStatus.BLOCKED, mission.getStatus());
        assertEquals("Severe debris in channel", mission.getFailureOrBlockReason());

        mission.resume("OPERATOR");
        assertEquals(MissionStatus.IN_PROGRESS, mission.getStatus());
        assertNull(mission.getFailureOrBlockReason());
    }

    @Test
    @DisplayName("Advancing an already completed mission throws IllegalStateException")
    void testCannotAdvanceTerminalMission() {
        RescueMission mission = new RescueMission("MSN-103", "PLAN-01", 50L, "CORR-50");
        mission.dispatch("A");
        mission.arriveAtScene("A");
        mission.startEvacuation("A");
        mission.arriveAtShelter("A");
        mission.confirmCompletion("A");

        assertThrows(IllegalStateException.class, () -> mission.dispatch("B"));
    }
}


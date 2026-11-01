package com.floodrescue.rescue.domain;

import com.floodrescue.rescue.domain.model.RescueAssessment;
import com.floodrescue.rescue.domain.value.AccessCondition;
import com.floodrescue.rescue.domain.value.WaterCondition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 2 & 3: RescueAssessment Domain Entity Tests")
class RescueAssessmentTest {

    @Test
    @DisplayName("Unknown values are modeled explicitly and not converted to 0")
    void testUnknownValuesPreserved() {
        RescueAssessment assessment = new RescueAssessment(
                1L, 42L, 1,
                null, null, null, null, null, null,
                WaterCondition.unknown(), AccessCondition.unknown(),
                true, LocalDateTime.now(), "Initial call"
        );

        assertTrue(assessment.getPeopleToRescue().isEmpty(), "peopleToRescue must be empty OptionalInt when unknown");
        assertTrue(assessment.getInjuredCount().isEmpty(), "injuredCount must be empty OptionalInt when unknown");
        assertTrue(assessment.getChildrenCount().isEmpty(), "childrenCount must be empty OptionalInt when unknown");
        assertTrue(assessment.getElderlyCount().isEmpty(), "elderlyCount must be empty OptionalInt when unknown");
        assertNull(assessment.getRawPeopleToRescue(), "Raw value must remain null");
    }

    @Test
    @DisplayName("Verified zero count is distinct from unknown")
    void testVerifiedZeroIsDistinctFromUnknown() {
        RescueAssessment assessment = new RescueAssessment(
                1L, 42L, 1,
                10, 0, 0, 0, null, null,
                WaterCondition.unknown(), AccessCondition.unknown(),
                true, LocalDateTime.now(), "Verified triage"
        );

        assertTrue(assessment.getInjuredCount().isPresent(), "Verified zero must be present");
        assertEquals(0, assessment.getInjuredCount().getAsInt(), "Value must be 0");
        assertTrue(assessment.getElderlyCount().isPresent());
        assertEquals(0, assessment.getElderlyCount().getAsInt());
        assertTrue(assessment.getMobilityLimitedCount().isEmpty(), "Unreported demographic must remain empty");
    }

    @Test
    @DisplayName("Negative demographic numbers are rejected with IllegalArgumentException")
    void testNegativeNumbersRejected() {
        assertThrows(IllegalArgumentException.class, () -> new RescueAssessment(
                1L, 42L, 1,
                -5, null, null, null, null, null,
                WaterCondition.unknown(), AccessCondition.unknown(),
                false, LocalDateTime.now(), ""
        ));

        assertThrows(IllegalArgumentException.class, () -> new RescueAssessment(
                1L, 42L, 1,
                10, -1, null, null, null, null,
                WaterCondition.unknown(), AccessCondition.unknown(),
                false, LocalDateTime.now(), ""
        ));
    }

    @Test
    @DisplayName("Target request ID is mandatory")
    void testNullRequestIdRejected() {
        assertThrows(IllegalArgumentException.class, () -> new RescueAssessment(
                1L, null, 1,
                5, 0, 1, 0, 0, 0,
                WaterCondition.unknown(), AccessCondition.unknown(),
                true, LocalDateTime.now(), ""
        ));
    }
}


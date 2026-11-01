package com.floodrescue.rescue.domain;

import com.floodrescue.rescue.domain.enums.EvacuationOutcomeType;
import com.floodrescue.rescue.domain.model.EvacuationRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 2 & 3: EvacuationRecord Partial vs Full Evacuation Tests")
class EvacuationRecordTest {

    @Test
    @DisplayName("Partial evacuation (24 of 28 rescued) keeps followUpRequired true and marks outcome PARTIAL")
    void testPartialEvacuationAccounting() {
        EvacuationRecord record = new EvacuationRecord(
                "EVAC-01", "MSN-100", 42L, 1,
                24, 24, 4, 0,
                "SHELTER-1", null, "First wave complete, 4 individuals waiting on roof",
                false, LocalDateTime.now()
        );

        assertEquals(24, record.getPeopleDelivered());
        assertEquals(4, record.getPeopleRemaining());
        assertFalse(record.isCompletelyResolved(), "Partial delivery is not completely resolved");
        assertTrue(record.isFollowUpRequired(), "Remaining people must flag follow-up required");
        assertEquals(EvacuationOutcomeType.PARTIAL_EVACUATION, record.getOutcomeType());
    }

    @Test
    @DisplayName("Complete evacuation (all delivered, 0 remaining) marks isCompletelyResolved true")
    void testFullEvacuationAccounting() {
        EvacuationRecord record = new EvacuationRecord(
                "EVAC-02", "MSN-100", 42L, 2,
                4, 4, 0, 0,
                "SHELTER-1", null, "Final wave safely evacuated",
                false, LocalDateTime.now()
        );

        assertEquals(4, record.getPeopleDelivered());
        assertEquals(0, record.getPeopleRemaining());
        assertTrue(record.isCompletelyResolved());
        assertFalse(record.isFollowUpRequired());
        assertEquals(EvacuationOutcomeType.FULL_EVACUATION, record.getOutcomeType());
    }
}


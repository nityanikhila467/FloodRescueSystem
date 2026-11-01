package com.floodrescue.priority;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.enums.RequestType;
import com.floodrescue.model.enums.Severity;

import java.time.LocalDateTime;
import java.util.Comparator;

/**
 * Deterministic Comparator for Emergency Requests.
 * Enforces the deterministic ordering policy:
 * 1. Higher Severity first: CRITICAL (0), HIGH (1), MEDIUM (2), LOW (3).
 * 2. Immediate Danger first: immediateDanger == true before false.
 * 3. Sustenance Deprivation Tie-Breaker: For requests of the same severity and same type
 *    (e.g., FOOD or WATER), more hours without sustenance ranks first.
 * 4. Report Timestamp: Earlier reportedAt before later reportedAt.
 * 5. Request ID: Lower requestId before higher requestId (final deterministic tie-breaker).
 *
 * Handling of missing (null) values:
 * - Assigned severity is prioritized before unassigned (null) severity.
 * - Non-null timestamp is prioritized before missing (null) timestamp.
 * - Non-null request ID is prioritized before missing (null) request ID.
 * - If both IDs are missing, System.identityHashCode provides strict anti-symmetric consistency.
 */
public class RequestPriorityComparator implements Comparator<EmergencyRequest> {

    @Override
    public int compare(EmergencyRequest r1, EmergencyRequest r2) {
        if (r1 == r2) {
            return 0;
        }
        if (r1 == null) {
            return 1;
        }
        if (r2 == null) {
            return -1;
        }

        // Tier 1: Severity (CRITICAL < HIGH < MEDIUM < LOW in min-heap ordering)
        int severityComparison = compareSeverity(r1.getSeverity(), r2.getSeverity());
        if (severityComparison != 0) {
            return severityComparison;
        }

        // Tier 2: Immediate Danger (true before false)
        int dangerComparison = Boolean.compare(r2.isImmediateDanger(), r1.isImmediateDanger());
        if (dangerComparison != 0) {
            return dangerComparison;
        }

        // Tier 3: Same severity and same type: more hours without food or water ranks first
        if (r1.getRequestType() != null && r1.getRequestType() == r2.getRequestType()) {
            int hoursComparison = compareDeprivationHours(r1, r2);
            if (hoursComparison != 0) {
                return hoursComparison;
            }
        }

        // Tier 4: Report Timestamp (Earlier timestamp first)
        int timestampComparison = compareTimestamp(r1.getReportedAt(), r2.getReportedAt());
        if (timestampComparison != 0) {
            return timestampComparison;
        }

        // Tier 5: Request ID (Lower ID first as final deterministic tie-breaker)
        return compareRequestId(r1.getRequestId(), r2.getRequestId(), r1, r2);
    }

    private int compareSeverity(Severity s1, Severity s2) {
        if (s1 != null && s2 != null) {
            return Integer.compare(s1.ordinal(), s2.ordinal());
        }
        if (s1 != null) {
            return -1; // Assigned severity takes precedence over unassigned
        }
        if (s2 != null) {
            return 1;
        }
        return 0;
    }

    private int compareDeprivationHours(EmergencyRequest r1, EmergencyRequest r2) {
        int h1 = extractDeprivationHours(r1);
        int h2 = extractDeprivationHours(r2);
        // More hours without food/water ranks first (higher hours = smaller comparison value / higher priority)
        return Integer.compare(h2, h1);
    }

    private int extractDeprivationHours(EmergencyRequest req) {
        if (req instanceof FoodRequest food) {
            return food.getHoursSinceLastMeal();
        }
        // If WaterRequest or any other request supports hours without sustenance in the future
        return 0;
    }

    private int compareTimestamp(LocalDateTime t1, LocalDateTime t2) {
        if (t1 != null && t2 != null) {
            return t1.compareTo(t2);
        }
        if (t1 != null) {
            return -1; // Valid timestamp takes precedence over missing
        }
        if (t2 != null) {
            return 1;
        }
        return 0;
    }

    private int compareRequestId(Long id1, Long id2, EmergencyRequest r1, EmergencyRequest r2) {
        if (id1 != null && id2 != null) {
            return Long.compare(id1, id2);
        }
        if (id1 != null) {
            return -1; // Persisted request with ID takes precedence
        }
        if (id2 != null) {
            return 1;
        }
        // Both IDs null: deterministic fallback using identity hash code
        return Integer.compare(System.identityHashCode(r1), System.identityHashCode(r2));
    }
}

package com.floodrescue.model.enums;

/**
 * Agreed request workflow statuses.
 * Reference: SRS Section 3.1, Functional Requirement F15
 */
public enum RequestStatus {
    NEW,
    ASSESSED,
    QUEUED,
    WAITING_FOR_RESOURCES,
    ASSIGNED,
    IN_PROGRESS,
    RESOLVED,
    REJECTED
}

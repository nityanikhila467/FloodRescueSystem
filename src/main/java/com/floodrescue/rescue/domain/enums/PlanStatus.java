package com.floodrescue.rescue.domain.enums;

/**
 * Lifecycle states of a generated Rescue & Evacuation Plan.
 * Enforces valid state transitions in the domain model.
 */
public enum PlanStatus {
    GENERATED,
    FEASIBLE,
    REJECTED,
    APPROVED,
    EXPIRED
}


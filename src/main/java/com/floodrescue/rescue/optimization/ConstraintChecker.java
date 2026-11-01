package com.floodrescue.rescue.optimization;

import com.floodrescue.rescue.domain.enums.ConstraintFailureType;
import com.floodrescue.rescue.domain.model.RescueAssessment;
import com.floodrescue.rescue.domain.model.Shelter;
import com.floodrescue.rescue.domain.value.RouteSummary;
import com.floodrescue.rescue.domain.value.WaterCondition;
import com.floodrescue.rescue.gateway.dto.BoatResource;
import com.floodrescue.rescue.gateway.dto.RescueTeamResource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Modular validator for Stage 1 hard feasibility constraints.
 * Eliminates any candidate combination that violates safety or operational availability before scoring.
 */
public class ConstraintChecker {

    public static class Evaluation {
        private final boolean feasible;
        private final List<ConstraintFailureType> failures;
        private final String rejectionExplanation;

        public Evaluation(boolean feasible, List<ConstraintFailureType> failures, String rejectionExplanation) {
            this.feasible = feasible;
            this.failures = failures != null ? Collections.unmodifiableList(new ArrayList<>(failures)) : Collections.emptyList();
            this.rejectionExplanation = rejectionExplanation != null ? rejectionExplanation : "";
        }

        public static Evaluation pass() {
            return new Evaluation(true, Collections.emptyList(), null);
        }

        public static Evaluation fail(List<ConstraintFailureType> failures, String reason) {
            return new Evaluation(false, failures, reason);
        }

        public boolean isFeasible() {
            return feasible;
        }

        public List<ConstraintFailureType> getFailures() {
            return failures;
        }

        public String getRejectionExplanation() {
            return rejectionExplanation;
        }
    }

    public Evaluation evaluate(RescueAssessment assessment, BoatResource boat,
                              RescueTeamResource team, Shelter shelter, RouteSummary route,
                              int tripsNeeded, int maxPermissibleTrips) {
        List<ConstraintFailureType> failures = new ArrayList<>();
        List<String> reasons = new ArrayList<>();

        // 1. Boat Availability
        if (boat == null || !boat.isAvailable()) {
            failures.add(ConstraintFailureType.RESOURCE_UNAVAILABLE);
            reasons.add(String.format("Boat %s is unavailable or assigned", boat != null ? boat.getName() : "Unknown"));
        }

        // 2. Team Availability
        if (team == null || !team.isAvailable()) {
            failures.add(ConstraintFailureType.RESOURCE_UNAVAILABLE);
            reasons.add(String.format("Team %s is unavailable or assigned", team != null ? team.getName() : "Unknown"));
        }

        // 3. Boat Water Suitability
        WaterCondition water = assessment.getWaterCondition();
        if (boat != null) {
            if (water.isDangerousCurrent() && !boat.isSwiftWaterCapable()) {
                failures.add(ConstraintFailureType.BOAT_UNSUITABLE_FOR_WATER);
                reasons.add(String.format("Boat %s is not certified for rapid/torrential currents", boat.getName()));
            }
            if (water.getDepthMeters().isPresent()) {
                double depth = water.getDepthMeters().getAsDouble();
                if (depth < (boat.getDraftMeters() + 0.1)) {
                    failures.add(ConstraintFailureType.BOAT_UNSUITABLE_FOR_WATER);
                    reasons.add(String.format("Water depth (%.1fm) is below safe draft margin for %s (%.1fm draft)",
                            depth, boat.getName(), boat.getDraftMeters()));
                }
            }
        }

        // 4. Team Qualifications
        if (team != null) {
            if (water.isDangerousCurrent() && !team.hasCertification("SWIFT_WATER_RESCUE")) {
                failures.add(ConstraintFailureType.TEAM_LACKS_QUALIFICATION);
                reasons.add(String.format("Team %s lacks SWIFT_WATER_RESCUE qualification", team.getName()));
            }
            if (assessment.hasCriticalMedicalNeed() && !team.hasCertification("PARAMEDIC_TRIAGE") && !team.hasCertification("CRITICAL_CARE")) {
                failures.add(ConstraintFailureType.TEAM_LACKS_QUALIFICATION);
                reasons.add(String.format("Team %s lacks paramedic/trauma medical qualification required for critical casualties", team.getName()));
            }
        }

        // 5. Equipment Requirements
        if (boat != null && assessment.hasCriticalMedicalNeed()) {
            boolean hasMedicalGear = boat.getEquippedGear().contains("STRETCHER") ||
                    boat.getEquippedGear().contains("TRAUMA_FIRST_AID_KIT");
            if (!hasMedicalGear) {
                failures.add(ConstraintFailureType.REQUIRED_EQUIPMENT_MISSING);
                reasons.add(String.format("Boat %s lacks required trauma stretcher or medical kit", boat.getName()));
            }
        }

        // 6. Max Permissible Trips
        if (tripsNeeded > maxPermissibleTrips) {
            failures.add(ConstraintFailureType.INSUFFICIENT_BOAT_CAPACITY);
            reasons.add(String.format("Operation requires %d trips exceeding safety threshold (%d max trips per boat)",
                    tripsNeeded, maxPermissibleTrips));
        }

        // 7. Shelter Capacity & Medical Care
        int evacueeCount = assessment.getEffectivePeopleCount();
        if (shelter == null || !shelter.isOpen()) {
            failures.add(ConstraintFailureType.SHELTER_FULL_OR_CLOSED);
            reasons.add(String.format("Destination shelter %s is closed", shelter != null ? shelter.getName() : "Unknown"));
        } else if (!shelter.canAccommodate(evacueeCount)) {
            failures.add(ConstraintFailureType.SHELTER_FULL_OR_CLOSED);
            reasons.add(String.format("Shelter %s has insufficient capacity (%d remaining vs %d required)",
                    shelter.getName(), shelter.getRemainingCapacity(), evacueeCount));
        } else if (assessment.hasCriticalMedicalNeed() && !shelter.isMedicalSupportAvailable()) {
            failures.add(ConstraintFailureType.SHELTER_LACKS_MEDICAL);
            reasons.add(String.format("Shelter %s does not provide required trauma medical triage facilities", shelter.getName()));
        }

        // 8. Route Navigability
        if (route == null || route.isBlocked()) {
            failures.add(ConstraintFailureType.ROUTE_BLOCKED_OR_RESTRICTED);
            reasons.add(String.format("Waterway corridor to %s is impassable: %s",
                    shelter != null ? shelter.getName() : "shelter",
                    route != null ? route.getBlockageReason() : "No route calculated"));
        }

        if (failures.isEmpty()) {
            return Evaluation.pass();
        }
        return Evaluation.fail(failures, String.join("; ", reasons));
    }
}


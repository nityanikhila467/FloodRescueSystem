package com.floodrescue.validation;

import com.floodrescue.dto.report.EmergencyReportDTO;
import com.floodrescue.dto.report.EvacuationNeedDTO;
import com.floodrescue.dto.report.FoodNeedDTO;
import com.floodrescue.dto.report.MedicalNeedDTO;
import com.floodrescue.dto.report.RescueNeedDTO;
import com.floodrescue.dto.report.WaterNeedDTO;
import com.floodrescue.exception.ValidationException;
import com.floodrescue.model.enums.RequestType;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Domain validator for emergency report submissions.
 * Validates whole submissions before any persistence operations (F3, F19, F30).
 */
@Component
public class RequestValidator {

    public void validate(EmergencyReportDTO report) {
        if (report == null) {
            throw new ValidationException("Report submission payload cannot be null");
        }

        Map<String, String> errors = new HashMap<>();

        // 1. Zone Validation
        if (report.getZoneId() == null) {
            errors.put("zoneId", "Zone ID is required");
        }

        // 2. People Affected Validation (if explicitly provided, must not be negative)
        if (report.getPeopleAffected() != null && report.getPeopleAffected() < 0) {
            errors.put("peopleAffected", "People affected count cannot be negative");
        }

        // 3. Contact Information (Least restrictive per Directive 6: optional, but bounded if present)
        if (report.getContactName() != null && report.getContactName().length() > 100) {
            errors.put("contactName", "Contact name cannot exceed 100 characters");
        }
        if (report.getContactPhone() != null && report.getContactPhone().length() > 20) {
            errors.put("contactPhone", "Contact phone cannot exceed 20 characters");
        }

        // 4. Request Types Selection Validation
        if (report.getSelectedTypes() == null || report.getSelectedTypes().isEmpty()) {
            errors.put("selectedTypes", "At least one emergency request type must be selected");
        } else {
            // Validate each selected request type
            for (RequestType type : report.getSelectedTypes()) {
                if (type == null) {
                    errors.put("selectedTypes", "Selected request types must not contain null elements");
                    continue;
                }
                switch (type) {
                    case MEDICAL -> validateMedical(report, errors);
                    case FOOD -> validateFood(report, errors);
                    case WATER -> validateWater(report, errors);
                    case RESCUE -> validateRescue(report, errors);
                    case EVACUATION -> validateEvacuation(report, errors);
                }
            }
        }

        // 5. Irrelevant Subtype Details Validation (SRS Section 3.1 & Master Prompt)
        // Rule: A subtype details DTO must only be provided when its corresponding RequestType
        // is selected. Providing non-null details for an unselected type is rejected to prevent
        // payload ambiguity. Absent (null) subtype DTOs for unselected types are permitted.
        Set<RequestType> selected = report.getSelectedTypes();
        if ((selected == null || !selected.contains(RequestType.MEDICAL)) && report.getMedicalDetails() != null) {
            errors.put("medicalDetails", "Medical details must not be provided when MEDICAL type is not selected");
        }
        if ((selected == null || !selected.contains(RequestType.FOOD)) && report.getFoodDetails() != null) {
            errors.put("foodDetails", "Food details must not be provided when FOOD type is not selected");
        }
        if ((selected == null || !selected.contains(RequestType.WATER)) && report.getWaterDetails() != null) {
            errors.put("waterDetails", "Water details must not be provided when WATER type is not selected");
        }
        if ((selected == null || !selected.contains(RequestType.RESCUE)) && report.getRescueDetails() != null) {
            errors.put("rescueDetails", "Rescue details must not be provided when RESCUE type is not selected");
        }
        if ((selected == null || !selected.contains(RequestType.EVACUATION)) && report.getEvacuationDetails() != null) {
            errors.put("evacuationDetails", "Evacuation details must not be provided when EVACUATION type is not selected");
        }

        if (!errors.isEmpty()) {
            throw new ValidationException("Validation failed for emergency report submission", errors);
        }
    }

    private void validateMedical(EmergencyReportDTO report, Map<String, String> errors) {
        MedicalNeedDTO med = report.getMedicalDetails();
        if (med == null) {
            errors.put("medicalDetails", "Medical details are required when MEDICAL type is selected");
            return;
        }
        if (med.getCriticalPatients() < 0) {
            errors.put("medicalDetails.criticalPatients", "Critical patients count cannot be negative");
        }
        if (med.getPatients() < 0) {
            errors.put("medicalDetails.patients", "Patients count cannot be negative");
        }
        if (med.getMedicalKitsRequired() < 0) {
            errors.put("medicalDetails.medicalKitsRequired", "Medical kits required cannot be negative");
        }
    }

    private void validateFood(EmergencyReportDTO report, Map<String, String> errors) {
        FoodNeedDTO food = report.getFoodDetails();
        if (food == null) {
            errors.put("foodDetails", "Food details are required when FOOD type is selected");
            return;
        }
        if (food.getFoodPacketsRequired() < 1) {
            errors.put("foodDetails.foodPacketsRequired", "Food packets required must be at least 1");
        }
        if (food.getHoursSinceLastMeal() < 0) {
            errors.put("foodDetails.hoursSinceLastMeal", "Hours since last meal cannot be negative");
        }
    }

    private void validateWater(EmergencyReportDTO report, Map<String, String> errors) {
        WaterNeedDTO water = report.getWaterDetails();
        if (water == null) {
            errors.put("waterDetails", "Water details are required when WATER type is selected");
            return;
        }
        double litres = water.getWaterLitresRequired();
        if (Double.isNaN(litres) || Double.isInfinite(litres) || litres <= 0.0) {
            errors.put("waterDetails.waterLitresRequired", "Water litres required must be a positive finite quantity");
        }
    }

    private void validateRescue(EmergencyReportDTO report, Map<String, String> errors) {
        RescueNeedDTO rescue = report.getRescueDetails();
        if (rescue == null) {
            errors.put("rescueDetails", "Rescue details are required when RESCUE type is selected");
            return;
        }
        if (rescue.getPeopleInImmediateDanger() < 0) {
            errors.put("rescueDetails.peopleInImmediateDanger", "People in immediate danger cannot be negative");
        }
    }

    private void validateEvacuation(EmergencyReportDTO report, Map<String, String> errors) {
        EvacuationNeedDTO evac = report.getEvacuationDetails();
        if (evac == null) {
            errors.put("evacuationDetails", "Evacuation details are required when EVACUATION type is selected");
            return;
        }
        if (evac.getChildren() < 0) {
            errors.put("evacuationDetails.children", "Children count cannot be negative");
        }
        if (evac.getElderly() < 0) {
            errors.put("evacuationDetails.elderly", "Elderly count cannot be negative");
        }
    }
}

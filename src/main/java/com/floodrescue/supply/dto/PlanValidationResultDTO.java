package com.floodrescue.supply.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * Result DTO containing the outcome of validating a draft supply delivery plan.
 */
public class PlanValidationResultDTO {

    private boolean valid;
    private List<String> errors = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();

    public PlanValidationResultDTO() {
    }

    public PlanValidationResultDTO(boolean valid, List<String> errors, List<String> warnings) {
        this.valid = valid;
        this.errors = errors != null ? errors : new ArrayList<>();
        this.warnings = warnings != null ? warnings : new ArrayList<>();
    }

    public static PlanValidationResultDTO ok(List<String> warnings) {
        return new PlanValidationResultDTO(true, new ArrayList<>(), warnings);
    }

    public static PlanValidationResultDTO failed(List<String> errors, List<String> warnings) {
        return new PlanValidationResultDTO(false, errors, warnings);
    }

    public boolean isValid() {
        return valid;
    }

    public void setValid(boolean valid) {
        this.valid = valid;
    }

    public List<String> getErrors() {
        return errors;
    }

    public void setErrors(List<String> errors) {
        this.errors = errors;
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public void setWarnings(List<String> warnings) {
        this.warnings = warnings;
    }
}


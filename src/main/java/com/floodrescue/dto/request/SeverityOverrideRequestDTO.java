package com.floodrescue.dto.request;

import com.floodrescue.model.enums.Severity;

/**
 * Request DTO for human officer severity override.
 */
public class SeverityOverrideRequestDTO {

    private Severity severity;
    private String reason;
    private String officerName;

    public SeverityOverrideRequestDTO() {
    }

    public SeverityOverrideRequestDTO(Severity severity, String reason, String officerName) {
        this.severity = severity;
        this.reason = reason;
        this.officerName = officerName;
    }

    public Severity getSeverity() {
        return severity;
    }

    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getOfficerName() {
        return officerName;
    }

    public void setOfficerName(String officerName) {
        this.officerName = officerName;
    }
}


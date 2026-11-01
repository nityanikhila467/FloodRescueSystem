package com.floodrescue.dto.report;

import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.RequestType;
import com.floodrescue.model.enums.Severity;

import java.time.LocalDateTime;

/**
 * Summary DTO of an individual created EmergencyRequest.
 */
public class CreatedRequestSummaryDTO {
    private Long requestId;
    private RequestType requestType;
    private String requestTypeLabel;
    private RequestStatus status;
    private Severity severity;
    private int peopleAffected;
    private LocalDateTime reportedAt;
    private String specificDetails;

    public CreatedRequestSummaryDTO() {
    }

    public CreatedRequestSummaryDTO(Long requestId, RequestType requestType, String requestTypeLabel,
                                   RequestStatus status, Severity severity, int peopleAffected,
                                   LocalDateTime reportedAt, String specificDetails) {
        this.requestId = requestId;
        this.requestType = requestType;
        this.requestTypeLabel = requestTypeLabel;
        this.status = status;
        this.severity = severity;
        this.peopleAffected = peopleAffected;
        this.reportedAt = reportedAt;
        this.specificDetails = specificDetails;
    }

    public Long getRequestId() {
        return requestId;
    }

    public void setRequestId(Long requestId) {
        this.requestId = requestId;
    }

    public RequestType getRequestType() {
        return requestType;
    }

    public void setRequestType(RequestType requestType) {
        this.requestType = requestType;
    }

    public String getRequestTypeLabel() {
        return requestTypeLabel;
    }

    public void setRequestTypeLabel(String requestTypeLabel) {
        this.requestTypeLabel = requestTypeLabel;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public void setStatus(RequestStatus status) {
        this.status = status;
    }

    public Severity getSeverity() {
        return severity;
    }

    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    public int getPeopleAffected() {
        return peopleAffected;
    }

    public void setPeopleAffected(int peopleAffected) {
        this.peopleAffected = peopleAffected;
    }

    public LocalDateTime getReportedAt() {
        return reportedAt;
    }

    public void setReportedAt(LocalDateTime reportedAt) {
        this.reportedAt = reportedAt;
    }

    public String getSpecificDetails() {
        return specificDetails;
    }

    public void setSpecificDetails(String specificDetails) {
        this.specificDetails = specificDetails;
    }
}

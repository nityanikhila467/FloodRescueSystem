package com.floodrescue.dto.report;

import java.util.ArrayList;
import java.util.List;

/**
 * Composite response returned after a multi-need emergency report is processed.
 */
public class ReportSubmissionResponseDTO {
    private String correlationId;
    private Integer zoneId;
    private String zoneName;
    private int totalRequestsCreated;
    private List<CreatedRequestSummaryDTO> createdRequests = new ArrayList<>();

    public ReportSubmissionResponseDTO() {
    }

    public ReportSubmissionResponseDTO(String correlationId, Integer zoneId, String zoneName, List<CreatedRequestSummaryDTO> createdRequests) {
        this.correlationId = correlationId;
        this.zoneId = zoneId;
        this.zoneName = zoneName;
        this.createdRequests = createdRequests != null ? createdRequests : new ArrayList<>();
        this.totalRequestsCreated = this.createdRequests.size();
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    public Integer getZoneId() {
        return zoneId;
    }

    public void setZoneId(Integer zoneId) {
        this.zoneId = zoneId;
    }

    public String getZoneName() {
        return zoneName;
    }

    public void setZoneName(String zoneName) {
        this.zoneName = zoneName;
    }

    public int getTotalRequestsCreated() {
        return totalRequestsCreated;
    }

    public void setTotalRequestsCreated(int totalRequestsCreated) {
        this.totalRequestsCreated = totalRequestsCreated;
    }

    public List<CreatedRequestSummaryDTO> getCreatedRequests() {
        return createdRequests;
    }

    public void setCreatedRequests(List<CreatedRequestSummaryDTO> createdRequests) {
        this.createdRequests = createdRequests != null ? createdRequests : new ArrayList<>();
        this.totalRequestsCreated = this.createdRequests.size();
    }
}

package com.floodrescue.dto.response;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.RequestType;
import com.floodrescue.model.enums.Severity;

import java.time.LocalDateTime;

/**
 * Response DTO representing an emergency request without exposing JPA entity graphs
 * or citizen contact details (preserving caller privacy).
 */
public class EmergencyRequestResponseDTO {

    private Long requestId;
    private String correlationId;
    private Integer zoneId;
    private String zoneName;
    private RequestType requestType;
    private String requestTypeLabel;
    private RequestStatus status;
    private Severity severity;
    private int peopleAffected;
    private boolean immediateDanger;
    private boolean reviewRequired;
    private String description;
    private LocalDateTime reportedAt;
    private String specificDetails;
    private boolean officerReviewed;
    private String overrideReason;
    private String reviewedBy;
    private LocalDateTime reviewedAt;

    public EmergencyRequestResponseDTO() {
    }

    public EmergencyRequestResponseDTO(Long requestId, String correlationId, Integer zoneId, String zoneName,
                                      RequestType requestType, String requestTypeLabel, RequestStatus status,
                                      Severity severity, int peopleAffected, boolean immediateDanger,
                                      boolean reviewRequired, String description, LocalDateTime reportedAt,
                                      String specificDetails) {
        this(requestId, correlationId, zoneId, zoneName, requestType, requestTypeLabel, status, severity,
                peopleAffected, immediateDanger, reviewRequired, description, reportedAt, specificDetails,
                false, null, null, null);
    }

    public EmergencyRequestResponseDTO(Long requestId, String correlationId, Integer zoneId, String zoneName,
                                      RequestType requestType, String requestTypeLabel, RequestStatus status,
                                      Severity severity, int peopleAffected, boolean immediateDanger,
                                      boolean reviewRequired, String description, LocalDateTime reportedAt,
                                      String specificDetails, boolean officerReviewed, String overrideReason,
                                      String reviewedBy, LocalDateTime reviewedAt) {
        this.requestId = requestId;
        this.correlationId = correlationId;
        this.zoneId = zoneId;
        this.zoneName = zoneName;
        this.requestType = requestType;
        this.requestTypeLabel = requestTypeLabel;
        this.status = status;
        this.severity = severity;
        this.peopleAffected = peopleAffected;
        this.immediateDanger = immediateDanger;
        this.reviewRequired = reviewRequired;
        this.description = description;
        this.reportedAt = reportedAt;
        this.specificDetails = specificDetails;
        this.officerReviewed = officerReviewed;
        this.overrideReason = overrideReason;
        this.reviewedBy = reviewedBy;
        this.reviewedAt = reviewedAt;
    }

    /**
     * Factory mapper converting an EmergencyRequest JPA entity to its REST response DTO.
     * Ensures contactName and contactPhone are never exposed.
     */
    public static EmergencyRequestResponseDTO fromEntity(EmergencyRequest entity) {
        if (entity == null) {
            return null;
        }
        return new EmergencyRequestResponseDTO(
                entity.getRequestId(),
                entity.getCorrelationId(),
                entity.getZoneId(),
                entity.getZoneName(),
                entity.getRequestType(),
                entity.getRequestTypeLabel(),
                entity.getStatus(),
                entity.getSeverity(),
                entity.getPeopleAffected(),
                entity.isImmediateDanger(),
                entity.isReviewRequired(),
                entity.getDescription(),
                entity.getReportedAt(),
                entity.getSpecificDetails(),
                entity.isOfficerReviewed(),
                entity.getOverrideReason(),
                entity.getReviewedBy(),
                entity.getReviewedAt()
        );
    }

    public Long getRequestId() {
        return requestId;
    }

    public void setRequestId(Long requestId) {
        this.requestId = requestId;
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

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    public void setImmediateDanger(boolean immediateDanger) {
        this.immediateDanger = immediateDanger;
    }

    public boolean isReviewRequired() {
        return reviewRequired;
    }

    public void setReviewRequired(boolean reviewRequired) {
        this.reviewRequired = reviewRequired;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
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

    public boolean isOfficerReviewed() {
        return officerReviewed;
    }

    public void setOfficerReviewed(boolean officerReviewed) {
        this.officerReviewed = officerReviewed;
    }

    public String getOverrideReason() {
        return overrideReason;
    }

    public void setOverrideReason(String overrideReason) {
        this.overrideReason = overrideReason;
    }

    public String getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(String reviewedBy) {
        this.reviewedBy = reviewedBy;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(LocalDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }
}

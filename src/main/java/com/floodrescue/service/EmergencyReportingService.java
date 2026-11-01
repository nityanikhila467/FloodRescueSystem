package com.floodrescue.service;

import com.floodrescue.dto.report.EmergencyReportDTO;
import com.floodrescue.dto.report.ReportSubmissionResponseDTO;
import com.floodrescue.model.EmergencyRequest;

import java.util.List;

/**
 * Service interface for Person 1 Emergency Reporting.
 * Reference: SRS Section 3.1 (F1-F7, F13, F19, F20), Master Prompt Section 5
 */
public interface EmergencyReportingService {

    /**
     * Atomically validates and persists an emergency submission,
     * creating separate polymorphic request objects per selected type
     * linked by a common correlation ID and recording SUBMITTED history events.
     */
    ReportSubmissionResponseDTO submitReport(EmergencyReportDTO report);

    /**
     * Retrieves an individual emergency request by its unique generated ID.
     */
    EmergencyRequest getRequestById(Long requestId);

    /**
     * Retrieves all emergency requests originating from the same multi-need reporting session.
     */
    List<EmergencyRequest> getRequestsByCorrelationId(String correlationId);
}

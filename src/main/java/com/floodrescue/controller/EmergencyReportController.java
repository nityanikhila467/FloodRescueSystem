package com.floodrescue.controller;

import com.floodrescue.dto.report.EmergencyReportDTO;
import com.floodrescue.dto.report.ReportSubmissionResponseDTO;
import com.floodrescue.dto.response.EmergencyRequestResponseDTO;
import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.service.EmergencyAssessmentService;
import com.floodrescue.service.EmergencyReportingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controller for citizen emergency reporting intake and multi-need batch assessment.
 * Reference: SRS Section 3.1 (F1-F7, F13, F19, F20), Master Prompt Section 5
 */
@RestController
@RequestMapping("/api/reports")
public class EmergencyReportController {

    private final EmergencyReportingService emergencyReportingService;
    private final EmergencyAssessmentService emergencyAssessmentService;

    public EmergencyReportController(EmergencyReportingService emergencyReportingService,
                                     EmergencyAssessmentService emergencyAssessmentService) {
        this.emergencyReportingService = emergencyReportingService;
        this.emergencyAssessmentService = emergencyAssessmentService;
    }

    /**
     * Submits an emergency report atomically.
     * Creates separate typed requests linked by a shared correlation ID.
     */
    @PostMapping
    public ResponseEntity<ReportSubmissionResponseDTO> submitReport(@RequestBody EmergencyReportDTO report) {
        ReportSubmissionResponseDTO response = emergencyReportingService.submitReport(report);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Retrieves all emergency requests originating from a specific reporting session.
     */
    @GetMapping("/{correlationId}")
    public ResponseEntity<List<EmergencyRequestResponseDTO>> getRequestsByCorrelationId(@PathVariable String correlationId) {
        List<EmergencyRequest> requests = emergencyReportingService.getRequestsByCorrelationId(correlationId);
        if (requests == null || requests.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        List<EmergencyRequestResponseDTO> dtos = requests.stream()
                .map(EmergencyRequestResponseDTO::fromEntity)
                .toList();
        return ResponseEntity.ok(dtos);
    }

    /**
     * Coordinates batch ML severity assessment for all requests belonging to a report correlation ID.
     */
    @PostMapping("/{correlationId}/assess")
    public ResponseEntity<List<EmergencyRequestResponseDTO>> assessRequestsByCorrelationId(@PathVariable String correlationId) {
        List<EmergencyRequest> existing = emergencyReportingService.getRequestsByCorrelationId(correlationId);
        if (existing == null || existing.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        List<EmergencyRequest> assessed = emergencyAssessmentService.assessRequestsByCorrelationId(correlationId);
        List<EmergencyRequestResponseDTO> dtos = assessed.stream()
                .map(EmergencyRequestResponseDTO::fromEntity)
                .toList();
        return ResponseEntity.ok(dtos);
    }
}

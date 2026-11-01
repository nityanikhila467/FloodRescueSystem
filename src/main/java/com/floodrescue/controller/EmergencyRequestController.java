package com.floodrescue.controller;

import com.floodrescue.dto.request.SeverityOverrideRequestDTO;
import com.floodrescue.dto.response.EmergencyRequestResponseDTO;
import com.floodrescue.dto.response.RequestEventDTO;
import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.RequestType;
import com.floodrescue.priority.PriorityManager;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.service.EmergencyAssessmentService;
import com.floodrescue.service.EmergencyReportingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controller for emergency request inspection, lifecycle history, operator review, and individual assessment.
 * Reference: SRS Section 3.1 (F8, F13-F15), Master Prompt Section 5, 6, 9
 */
@RestController
@RequestMapping("/api/requests")
public class EmergencyRequestController {

    private final EmergencyReportingService emergencyReportingService;
    private final EmergencyAssessmentService emergencyAssessmentService;
    private final EmergencyRequestRepository emergencyRequestRepository;
    private final HistoryRepository historyRepository;
    private final PriorityManager priorityManager;

    public EmergencyRequestController(EmergencyReportingService emergencyReportingService,
                                     EmergencyAssessmentService emergencyAssessmentService,
                                     EmergencyRequestRepository emergencyRequestRepository,
                                     HistoryRepository historyRepository,
                                     PriorityManager priorityManager) {
        this.emergencyReportingService = emergencyReportingService;
        this.emergencyAssessmentService = emergencyAssessmentService;
        this.emergencyRequestRepository = emergencyRequestRepository;
        this.historyRepository = historyRepository;
        this.priorityManager = priorityManager;
    }

    /**
     * Lists emergency requests with optional filtering by status, type, or correlation ID.
     */
    @GetMapping
    public ResponseEntity<List<EmergencyRequestResponseDTO>> getRequests(
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(required = false) RequestType type,
            @RequestParam(required = false) String correlationId) {

        List<EmergencyRequest> requests;

        if (correlationId != null && !correlationId.trim().isEmpty()) {
            requests = emergencyRequestRepository.findByCorrelationId(correlationId.trim());
        } else if (status != null && type != null) {
            requests = emergencyRequestRepository.findByStatusAndRequestType(status, type);
        } else if (status != null) {
            requests = emergencyRequestRepository.findByStatus(status);
        } else if (type != null) {
            requests = emergencyRequestRepository.findByRequestType(type);
        } else {
            requests = emergencyRequestRepository.findAll();
        }

        List<EmergencyRequestResponseDTO> dtos = requests.stream()
                .map(EmergencyRequestResponseDTO::fromEntity)
                .toList();

        return ResponseEntity.ok(dtos);
    }

    /**
     * Lists all requests requiring human operator review (status NEW, unassessed severity, or reviewRequired=true).
     */
    @GetMapping("/review")
    public ResponseEntity<List<EmergencyRequestResponseDTO>> getReviewRequests() {
        List<EmergencyRequest> reviewRequests = priorityManager.getPendingReviewRequests();
        List<EmergencyRequestResponseDTO> dtos = reviewRequests.stream()
                .map(EmergencyRequestResponseDTO::fromEntity)
                .toList();
        return ResponseEntity.ok(dtos);
    }

    /**
     * Retrieves an individual emergency request by its unique generated ID.
     */
    @GetMapping("/{id}")
    public ResponseEntity<EmergencyRequestResponseDTO> getRequestById(@PathVariable Long id) {
        EmergencyRequest request = emergencyReportingService.getRequestById(id);
        if (request == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(EmergencyRequestResponseDTO.fromEntity(request));
    }

    /**
     * Assesses or re-assesses the severity of an individual emergency request using the ML predictor.
     */
    @PostMapping("/{id}/assess")
    public ResponseEntity<EmergencyRequestResponseDTO> assessRequest(@PathVariable Long id) {
        EmergencyRequest assessed = emergencyAssessmentService.assessRequest(id);
        return ResponseEntity.ok(EmergencyRequestResponseDTO.fromEntity(assessed));
    }

    /**
     * Human officer override for request severity.
     * Enforces that override reason is required and cannot be blank.
     */
    @PostMapping("/{id}/override-severity")
    public ResponseEntity<?> overrideSeverity(
            @PathVariable Long id,
            @RequestBody SeverityOverrideRequestDTO dto) {
        if (dto == null || dto.getReason() == null || dto.getReason().trim().isEmpty()) {
            return ResponseEntity.badRequest().body("Override reason is required and cannot be blank");
        }
        if (dto.getSeverity() == null) {
            return ResponseEntity.badRequest().body("New severity must be specified (CRITICAL, HIGH, MEDIUM, LOW)");
        }
        try {
            EmergencyRequest updated = emergencyAssessmentService.overrideSeverity(
                    id, dto.getSeverity(), dto.getReason(), dto.getOfficerName());
            return ResponseEntity.ok(EmergencyRequestResponseDTO.fromEntity(updated));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Human officer accepts and confirms the ML predicted severity.
     */
    @PostMapping("/{id}/accept-severity")
    public ResponseEntity<?> acceptSeverity(
            @PathVariable Long id,
            @RequestParam(required = false, defaultValue = "OFFICER") String officerName) {
        try {
            EmergencyRequest updated = emergencyAssessmentService.acceptSeverity(id, officerName);
            return ResponseEntity.ok(EmergencyRequestResponseDTO.fromEntity(updated));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Retrieves the chronological audit history events for an individual request.
     */
    @GetMapping("/{id}/history")
    public ResponseEntity<List<RequestEventDTO>> getRequestHistory(@PathVariable Long id) {
        if (!emergencyRequestRepository.existsById(id)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        List<RequestEvent> events = historyRepository.findByRequestIdOrderByEventTimestampAsc(id);
        List<RequestEventDTO> dtos = events.stream()
                .map(RequestEventDTO::fromEntity)
                .toList();
        return ResponseEntity.ok(dtos);
    }
}

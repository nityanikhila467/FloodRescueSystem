package com.floodrescue.service.impl;

import com.floodrescue.dto.report.CreatedRequestSummaryDTO;
import com.floodrescue.dto.report.EmergencyReportDTO;
import com.floodrescue.dto.report.ReportSubmissionResponseDTO;
import com.floodrescue.exception.ZoneNotFoundException;
import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.EvacuationRequest;
import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.RescueRequest;
import com.floodrescue.model.WaterRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.AccessDifficulty;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.RequestType;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.repository.ZoneRepository;
import com.floodrescue.service.EmergencyReportingService;
import com.floodrescue.validation.RequestValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Implementation of EmergencyReportingService.
 * Enforces atomic creation of multi-need requests and SUBMITTED history logging.
 * Reference: SRS F1-F7, F13, F19, F20, Master Prompt Section 4.5 & 5
 */
@Service
@Transactional(readOnly = true)
public class EmergencyReportingServiceImpl implements EmergencyReportingService {

    private final ZoneRepository zoneRepository;
    private final EmergencyRequestRepository emergencyRequestRepository;
    private final HistoryRepository historyRepository;
    private final RequestValidator requestValidator;

    public EmergencyReportingServiceImpl(ZoneRepository zoneRepository,
                                         EmergencyRequestRepository emergencyRequestRepository,
                                         HistoryRepository historyRepository,
                                         RequestValidator requestValidator) {
        this.zoneRepository = zoneRepository;
        this.emergencyRequestRepository = emergencyRequestRepository;
        this.historyRepository = historyRepository;
        this.requestValidator = requestValidator;
    }

    @Override
    @Transactional
    public ReportSubmissionResponseDTO submitReport(EmergencyReportDTO report) {
        // 1. Validate the entire submission before committing any state
        requestValidator.validate(report);

        // 2. Load the zone or fail if unknown
        Zone zone = zoneRepository.findById(report.getZoneId())
                .orElseThrow(() -> new ZoneNotFoundException(report.getZoneId()));

        // 3. Generate a shared correlation ID for all requests resulting from this session
        String correlationId = "REP-" + UUID.randomUUID();

        List<CreatedRequestSummaryDTO> summaries = new ArrayList<>();

        // 4. Create separate, correctly typed request objects for each selected need
        for (RequestType type : report.getSelectedTypes()) {
            EmergencyRequest request = buildTypedRequest(type, report, zone, correlationId);

            // Persist the request
            EmergencyRequest saved = emergencyRequestRepository.save(request);

            // Record creation history event (F13, F14)
            RequestEvent event = new RequestEvent(
                    saved.getRequestId(),
                    correlationId,
                    "SUBMISSION",
                    null,
                    RequestStatus.NEW.name(),
                    "CITIZEN_REPORTER",
                    "Emergency report submitted for " + saved.getRequestTypeLabel()
            );
            historyRepository.save(event);

            // Build response summary (status is NEW, severity is unassigned)
            summaries.add(new CreatedRequestSummaryDTO(
                    saved.getRequestId(),
                    saved.getRequestType(),
                    saved.getRequestTypeLabel(),
                    saved.getStatus(),
                    saved.getSeverity(),
                    saved.getPeopleAffected(),
                    saved.getReportedAt(),
                    saved.getSpecificDetails()
            ));
        }

        return new ReportSubmissionResponseDTO(correlationId, zone.getZoneId(), zone.getZoneName(), summaries);
    }

    @Override
    public EmergencyRequest getRequestById(Long requestId) {
        return emergencyRequestRepository.findById(requestId).orElse(null);
    }

    @Override
    public List<EmergencyRequest> getRequestsByCorrelationId(String correlationId) {
        return emergencyRequestRepository.findByCorrelationId(correlationId);
    }

    private EmergencyRequest buildTypedRequest(RequestType type, EmergencyReportDTO report, Zone zone, String correlationId) {
        EmergencyRequest request = switch (type) {
            case MEDICAL -> {
                MedicalRequest med = new MedicalRequest();
                if (report.getMedicalDetails() != null) {
                    med.setCriticalPatients(report.getMedicalDetails().getCriticalPatients());
                    med.setPatients(report.getMedicalDetails().getPatients());
                    med.setMedicalKitsRequired(report.getMedicalDetails().getMedicalKitsRequired());
                    med.setMedicalCondition(report.getMedicalDetails().getMedicalCondition());
                }
                yield med;
            }
            case FOOD -> {
                FoodRequest food = new FoodRequest();
                if (report.getFoodDetails() != null) {
                    food.setFoodPacketsRequired(report.getFoodDetails().getFoodPacketsRequired());
                    food.setHoursSinceLastMeal(report.getFoodDetails().getHoursSinceLastMeal());
                    food.setDietaryRestrictions(report.getFoodDetails().getDietaryRestrictions());
                }
                yield food;
            }
            case WATER -> {
                WaterRequest water = new WaterRequest();
                if (report.getWaterDetails() != null) {
                    water.setWaterLitresRequired(report.getWaterDetails().getWaterLitresRequired());
                }
                yield water;
            }
            case RESCUE -> {
                RescueRequest rescue = new RescueRequest();
                if (report.getRescueDetails() != null) {
                    rescue.setPeopleInImmediateDanger(report.getRescueDetails().getPeopleInImmediateDanger());
                    rescue.setAccessDifficulty(report.getRescueDetails().getAccessDifficulty() != null
                            ? report.getRescueDetails().getAccessDifficulty()
                            : AccessDifficulty.UNKNOWN);
                    rescue.setHazardDetails(report.getRescueDetails().getHazardDetails());
                }
                yield rescue;
            }
            case EVACUATION -> {
                EvacuationRequest evac = new EvacuationRequest();
                if (report.getEvacuationDetails() != null) {
                    evac.setChildren(report.getEvacuationDetails().getChildren());
                    evac.setElderly(report.getEvacuationDetails().getElderly());
                    evac.setPreferredDestination(report.getEvacuationDetails().getPreferredDestination());
                }
                yield evac;
            }
        };

        // Populate common fields
        request.setZone(zone);
        if (request.getPeopleAffected() == 0 && report.getPeopleAffected() != null) {
            request.setPeopleAffected(report.getPeopleAffected());
        }
        request.setDescription(report.getDescription());
        request.setContactName(report.getContactName());
        request.setContactPhone(report.getContactPhone());
        request.setImmediateDanger(report.isImmediateDanger() || request.isImmediateDanger());
        request.setCorrelationId(correlationId);
        request.setStatus(RequestStatus.NEW);
        request.setSeverity(null);             // Severity strictly unassigned until assessment
        request.setReviewRequired(false);

        return request;
    }
}

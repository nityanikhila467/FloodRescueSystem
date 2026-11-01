package com.floodrescue.rescue.service.impl;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.EvacuationRequest;
import com.floodrescue.model.MedicalRequest;
import com.floodrescue.model.RescueRequest;
import com.floodrescue.model.enums.AccessDifficulty;
import com.floodrescue.rescue.domain.model.EvacuationRecord;
import com.floodrescue.rescue.domain.model.RescueAssessment;
import com.floodrescue.rescue.domain.value.AccessCondition;
import com.floodrescue.rescue.domain.value.WaterCondition;
import com.floodrescue.rescue.gateway.RequestGateway;
import com.floodrescue.rescue.repository.EvacuationRecordRepository;
import com.floodrescue.rescue.repository.RescueAssessmentRepository;
import com.floodrescue.rescue.service.RescueAssessmentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Service implementation for creating and managing append-only RescueAssessment entities.
 * Automatically accounts for partial evacuations: if a request has previous evacuation delivery records,
 * subsequent assessments and plan optimizations reflect the remaining headcount in the hazard zone.
 */
@Service
public class RescueAssessmentServiceImpl implements RescueAssessmentService {

    private static final Logger log = LoggerFactory.getLogger(RescueAssessmentServiceImpl.class);

    private final RescueAssessmentRepository assessmentRepository;
    private final RequestGateway requestGateway;
    private final EvacuationRecordRepository evacuationRecordRepository;

    public RescueAssessmentServiceImpl(RescueAssessmentRepository assessmentRepository,
                                      RequestGateway requestGateway,
                                      EvacuationRecordRepository evacuationRecordRepository) {
        this.assessmentRepository = assessmentRepository;
        this.requestGateway = requestGateway;
        this.evacuationRecordRepository = evacuationRecordRepository;
    }

    @Override
    public RescueAssessment assessRequest(Long requestId) {
        if (requestId == null) {
            throw new IllegalArgumentException("Request ID cannot be null");
        }

        EmergencyRequest request = requestGateway.getRequestById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Emergency request not found: " + requestId));

        int nextVersion = assessmentRepository.findLatestByRequestId(requestId)
                .map(a -> a.getVersion() + 1)
                .orElse(1);

        Integer peopleToRescue = null;
        Integer injured = null;
        Integer children = null;
        Integer elderly = null;
        Integer mobilityLimited = null;
        Integer criticalMedical = null;
        AccessDifficulty accessDifficulty = AccessDifficulty.UNKNOWN;
        String hazards = "";
        boolean shelterRequired = false;

        // Extract category-specific demographic facts
        if (request instanceof RescueRequest rescue) {
            peopleToRescue = rescue.getPeopleInImmediateDanger();
            accessDifficulty = rescue.getAccessDifficulty() != null ? rescue.getAccessDifficulty() : AccessDifficulty.UNKNOWN;
            hazards = rescue.getHazardDetails() != null ? rescue.getHazardDetails() : "";
            shelterRequired = true;
        } else if (request instanceof EvacuationRequest evac) {
            children = evac.getChildren();
            elderly = evac.getElderly();
            peopleToRescue = evac.getPeopleAffected();
            shelterRequired = true;
        } else if (request instanceof MedicalRequest med) {
            criticalMedical = med.getCriticalPatients();
            injured = med.getPatients();
            peopleToRescue = med.getPeopleAffected();
            shelterRequired = true;
        } else {
            // General fallback
            peopleToRescue = request.getPeopleAffected() > 0 ? request.getPeopleAffected() : null;
        }

        // Account for previous partial evacuations if recorded for this request
        List<EvacuationRecord> evacRecords = evacuationRecordRepository.findByRequestId(requestId);
        if (!evacRecords.isEmpty()) {
            int totalDelivered = evacRecords.stream().mapToInt(EvacuationRecord::getPeopleDelivered).sum();
            int orig = request.getPeopleAffected();
            if (request instanceof RescueRequest r) {
                orig = Math.max(orig, r.getPeopleInImmediateDanger());
            }
            int remaining = orig > 0 ? Math.max(0, orig - totalDelivered) : evacRecords.get(evacRecords.size() - 1).getPeopleRemaining();
            peopleToRescue = remaining;
            log.info("Tactical assessment for Request #{}: remaining people set to {} from evacuation records (Delivered: {}/{})",
                    requestId, peopleToRescue, totalDelivered, orig);
        }

        // Hydrological conditions from zone water level if present
        Double waterDepth = null;
        if (request.getZone() != null) {
            waterDepth = request.getZone().getWaterLevel();
        }

        WaterCondition waterCondition = new WaterCondition(
                waterDepth,
                (waterDepth != null && waterDepth >= 2.5) ? "RAPID" : "MODERATE",
                (waterDepth != null && waterDepth >= 3.0) ? "RISING" : "STABLE"
        );

        AccessCondition accessCondition = new AccessCondition(
                accessDifficulty,
                hazards,
                accessDifficulty == AccessDifficulty.DIFFICULT || accessDifficulty == AccessDifficulty.BLOCKED || (waterDepth != null && waterDepth > 1.0)
        );

        RescueAssessment assessment = new RescueAssessment(
                null,
                requestId,
                nextVersion,
                peopleToRescue,
                injured,
                children,
                elderly,
                mobilityLimited,
                criticalMedical,
                waterCondition,
                accessCondition,
                shelterRequired,
                LocalDateTime.now(),
                "Synthesized from Emergency Reporting request #" + requestId
        );

        RescueAssessment saved = assessmentRepository.save(assessment);
        log.info("Recorded RescueAssessment #{} v{} for Request #{}", saved.getAssessmentId(), saved.getVersion(), requestId);
        return saved;
    }

    @Override
    public Optional<RescueAssessment> getLatestAssessment(Long requestId) {
        if (requestId == null) return Optional.empty();
        Optional<RescueAssessment> latestOpt = assessmentRepository.findLatestByRequestId(requestId);

        List<EvacuationRecord> evacRecords = evacuationRecordRepository.findByRequestId(requestId);
        if (!evacRecords.isEmpty()) {
            Optional<EmergencyRequest> reqOpt = requestGateway.getRequestById(requestId);
            int orig = 0;
            if (reqOpt.isPresent()) {
                orig = reqOpt.get().getPeopleAffected();
                if (reqOpt.get() instanceof RescueRequest r) {
                    orig = Math.max(orig, r.getPeopleInImmediateDanger());
                }
            }
            int totalDelivered = evacRecords.stream().mapToInt(EvacuationRecord::getPeopleDelivered).sum();
            int remaining = orig > 0 ? Math.max(0, orig - totalDelivered) : evacRecords.get(evacRecords.size() - 1).getPeopleRemaining();

            // If an assessment exists and its headcount does not match the remaining headcount, update it
            if (latestOpt.isEmpty() || latestOpt.get().getPeopleToRescue().isEmpty() || latestOpt.get().getPeopleToRescue().getAsInt() != remaining) {
                RescueAssessment base = latestOpt.orElseGet(() -> assessRequest(requestId));
                RescueAssessment updated = new RescueAssessment(
                        null,
                        requestId,
                        base.getVersion() + 1,
                        remaining,
                        base.getRawInjuredCount(),
                        base.getRawChildrenCount(),
                        base.getRawElderlyCount(),
                        base.getRawMobilityLimitedCount(),
                        base.getRawCriticalMedicalCases(),
                        base.getWaterCondition(),
                        base.getAccessCondition(),
                        base.isShelterRequired(),
                        LocalDateTime.now(),
                        "Tactical reassessment: " + remaining + " people remaining in flood zone following partial evacuation"
                );
                RescueAssessment saved = assessmentRepository.save(updated);
                log.info("Auto-updated RescueAssessment #{} v{} for Request #{} with remaining count {}",
                        saved.getAssessmentId(), saved.getVersion(), requestId, remaining);
                return Optional.of(saved);
            }
        }

        return latestOpt;
    }

    @Override
    public List<RescueAssessment> getAssessmentHistory(Long requestId) {
        return assessmentRepository.findByRequestId(requestId);
    }

    @Override
    public RescueAssessment recordUpdatedAssessment(Long requestId, Integer peopleToRescue, Integer injured,
                                                    Integer children, Integer elderly, Integer mobilityLimited,
                                                    Integer criticalMedical, Double waterDepth, String currentSpeed,
                                                    String waterTrend, boolean shelterRequired, String notes) {
        if (requestId == null) {
            throw new IllegalArgumentException("Request ID cannot be null");
        }

        int nextVersion = assessmentRepository.findLatestByRequestId(requestId)
                .map(a -> a.getVersion() + 1)
                .orElse(1);

        WaterCondition water = new WaterCondition(waterDepth, currentSpeed, waterTrend);
        AccessCondition access = new AccessCondition(AccessDifficulty.UNKNOWN, notes, true);

        RescueAssessment assessment = new RescueAssessment(
                null,
                requestId,
                nextVersion,
                peopleToRescue,
                injured,
                children,
                elderly,
                mobilityLimited,
                criticalMedical,
                water,
                access,
                shelterRequired,
                LocalDateTime.now(),
                notes
        );

        RescueAssessment saved = assessmentRepository.save(assessment);
        log.info("Recorded updated RescueAssessment #{} v{} for Request #{}", saved.getAssessmentId(), saved.getVersion(), requestId);
        return saved;
    }
}

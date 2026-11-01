package com.floodrescue.rescue.repository;

import com.floodrescue.rescue.domain.model.RescueAssessment;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe in-memory repository for append-only RescueAssessment entities.
 * Preserves assessment history per request without altering external tables.
 */
@Repository
public class InMemoryRescueAssessmentRepository implements RescueAssessmentRepository {

    private final Map<Long, RescueAssessment> storage = new ConcurrentHashMap<>();
    private final AtomicLong idGenerator = new AtomicLong(100);

    @Override
    public synchronized RescueAssessment save(RescueAssessment assessment) {
        if (assessment == null) {
            throw new IllegalArgumentException("Assessment cannot be null");
        }

        Long id = assessment.getAssessmentId();
        if (id == null) {
            id = idGenerator.incrementAndGet();
            assessment = new RescueAssessment(
                    id,
                    assessment.getRequestId(),
                    assessment.getVersion(),
                    assessment.getRawPeopleToRescue(),
                    assessment.getRawInjuredCount(),
                    assessment.getRawChildrenCount(),
                    assessment.getRawElderlyCount(),
                    assessment.getRawMobilityLimitedCount(),
                    assessment.getRawCriticalMedicalCases(),
                    assessment.getWaterCondition(),
                    assessment.getAccessCondition(),
                    assessment.isShelterRequired(),
                    assessment.getAssessedAt(),
                    assessment.getAssessmentNotes()
            );
        }
        storage.put(id, assessment);
        return assessment;
    }

    @Override
    public Optional<RescueAssessment> findById(Long assessmentId) {
        if (assessmentId == null) return Optional.empty();
        return Optional.ofNullable(storage.get(assessmentId));
    }

    @Override
    public List<RescueAssessment> findByRequestId(Long requestId) {
        if (requestId == null) return Collections.emptyList();
        return storage.values().stream()
                .filter(a -> requestId.equals(a.getRequestId()))
                .sorted(Comparator.comparingInt(RescueAssessment::getVersion))
                .toList();
    }

    @Override
    public Optional<RescueAssessment> findLatestByRequestId(Long requestId) {
        if (requestId == null) return Optional.empty();
        return storage.values().stream()
                .filter(a -> requestId.equals(a.getRequestId()))
                .max(Comparator.comparingInt(RescueAssessment::getVersion));
    }

    @Override
    public List<RescueAssessment> findAll() {
        return Collections.unmodifiableList(new ArrayList<>(storage.values()));
    }
}


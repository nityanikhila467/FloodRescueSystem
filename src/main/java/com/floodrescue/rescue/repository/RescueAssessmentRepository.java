package com.floodrescue.rescue.repository;

import com.floodrescue.rescue.domain.model.RescueAssessment;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface managing append-only RescueAssessment entities.
 */
public interface RescueAssessmentRepository {

    RescueAssessment save(RescueAssessment assessment);

    Optional<RescueAssessment> findById(Long assessmentId);

    List<RescueAssessment> findByRequestId(Long requestId);

    Optional<RescueAssessment> findLatestByRequestId(Long requestId);

    List<RescueAssessment> findAll();
}


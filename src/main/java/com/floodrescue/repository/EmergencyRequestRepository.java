package com.floodrescue.repository;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.RequestType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA repository for EmergencyRequest and its polymorphic subtypes.
 * Extends JpaRepository (no JdbcTemplate / manual SQL).
 */
@Repository
public interface EmergencyRequestRepository extends JpaRepository<EmergencyRequest, Long> {
    List<EmergencyRequest> findByStatus(RequestStatus status);
    List<EmergencyRequest> findByRequestType(RequestType requestType);
    List<EmergencyRequest> findByCorrelationId(String correlationId);
    List<EmergencyRequest> findByReviewRequiredTrue();
    List<EmergencyRequest> findBySeverityIsNull();
    List<EmergencyRequest> findByOfficerReviewedFalse();
    List<EmergencyRequest> findByStatusAndRequestType(RequestStatus status, RequestType requestType);
}

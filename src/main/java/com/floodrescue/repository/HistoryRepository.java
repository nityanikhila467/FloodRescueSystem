package com.floodrescue.repository;

import com.floodrescue.model.RequestEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA repository for the request history audit trail.
 * Extends JpaRepository (no JdbcTemplate / manual SQL).
 */
@Repository
public interface HistoryRepository extends JpaRepository<RequestEvent, Long> {
    List<RequestEvent> findByRequestIdOrderByEventTimestampAsc(Long requestId);
    List<RequestEvent> findByCorrelationIdOrderByEventTimestampAsc(String correlationId);
}

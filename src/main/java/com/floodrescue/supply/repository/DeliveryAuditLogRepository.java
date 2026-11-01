package com.floodrescue.supply.repository;

import com.floodrescue.supply.domain.model.DeliveryAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA Repository for DeliveryAuditLog entity.
 */
@Repository
public interface DeliveryAuditLogRepository extends JpaRepository<DeliveryAuditLog, Long> {

    List<DeliveryAuditLog> findAllByOrderByTimestampDesc();

    List<DeliveryAuditLog> findByOldPlanIdOrNewPlanId(Long oldPlanId, Long newPlanId);
}


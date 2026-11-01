package com.floodrescue.supply.repository;

import com.floodrescue.supply.domain.enums.DeliveryStatus;
import com.floodrescue.supply.domain.model.DeliveryMission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA Repository for DeliveryMission execution records.
 */
@Repository
public interface DeliveryMissionRepository extends JpaRepository<DeliveryMission, Long> {

    Optional<DeliveryMission> findByDeliveryPlanPlanId(Long planId);

    List<DeliveryMission> findByDeliveryStatus(DeliveryStatus deliveryStatus);

    List<DeliveryMission> findByDeliveryStatusIn(Collection<DeliveryStatus> statuses);
}


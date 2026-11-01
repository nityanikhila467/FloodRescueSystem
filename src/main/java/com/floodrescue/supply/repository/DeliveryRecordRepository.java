package com.floodrescue.supply.repository;

import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.DeliveryRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA Repository for verified DeliveryRecord outcomes.
 */
@Repository
public interface DeliveryRecordRepository extends JpaRepository<DeliveryRecord, Long> {

    List<DeliveryRecord> findByRequestId(Long requestId);

    List<DeliveryRecord> findByDeliveryMissionMissionId(Long missionId);

    List<DeliveryRecord> findByDeliveryStopStopId(Long stopId);

    List<DeliveryRecord> findByRequestIdAndSupplyItemType(Long requestId, SupplyItemType supplyItemType);
}


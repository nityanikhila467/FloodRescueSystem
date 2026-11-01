package com.floodrescue.rescue.repository;

import com.floodrescue.rescue.domain.model.EvacuationRecord;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface managing verified EvacuationRecord entities.
 */
public interface EvacuationRecordRepository {

    EvacuationRecord save(EvacuationRecord record);

    Optional<EvacuationRecord> findById(String recordId);

    List<EvacuationRecord> findByMissionId(String missionId);

    List<EvacuationRecord> findByRequestId(Long requestId);

    List<EvacuationRecord> findAll();
}


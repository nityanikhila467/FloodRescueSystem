package com.floodrescue.rescue.repository;

import com.floodrescue.rescue.domain.model.EvacuationRecord;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory repository for EvacuationRecord entities.
 */
@Repository
public class InMemoryEvacuationRecordRepository implements EvacuationRecordRepository {

    private final Map<String, EvacuationRecord> storage = new ConcurrentHashMap<>();

    @Override
    public synchronized EvacuationRecord save(EvacuationRecord record) {
        if (record == null) {
            throw new IllegalArgumentException("EvacuationRecord cannot be null");
        }
        storage.put(record.getRecordId(), record);
        return record;
    }

    @Override
    public Optional<EvacuationRecord> findById(String recordId) {
        if (recordId == null) return Optional.empty();
        return Optional.ofNullable(storage.get(recordId));
    }

    @Override
    public List<EvacuationRecord> findByMissionId(String missionId) {
        if (missionId == null) return Collections.emptyList();
        return storage.values().stream()
                .filter(r -> missionId.equals(r.getMissionId()))
                .sorted(Comparator.comparingInt(EvacuationRecord::getTripNumber))
                .toList();
    }

    @Override
    public List<EvacuationRecord> findByRequestId(Long requestId) {
        if (requestId == null) return Collections.emptyList();
        return storage.values().stream()
                .filter(r -> requestId.equals(r.getRequestId()))
                .sorted(Comparator.comparing(EvacuationRecord::getRecordedAt)
                        .thenComparing(EvacuationRecord::getRecordId))
                .toList();
    }

    @Override
    public List<EvacuationRecord> findAll() {
        return Collections.unmodifiableList(new ArrayList<>(storage.values()));
    }
}


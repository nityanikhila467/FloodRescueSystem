package com.floodrescue.controller;

import com.floodrescue.dto.response.EmergencyRequestResponseDTO;
import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.priority.PriorityManager;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controller exposing a strictly read-only view of the operational priority queue.
 * Ordering is governed deterministically by RequestPriorityComparator.
 *
 * Operational Separation Notice:
 * Dispatching and operational status updates are deferred to teammate workflows (Person 2 & 3).
 * No mutating queue endpoints (e.g., poll, sync) are exposed in this phase.
 *
 * Reference: SRS Section 3.1 (F8-F12, F15), Master Prompt Section 7
 */
@RestController
@RequestMapping("/api/queue")
public class PriorityQueueController {

    private final PriorityManager priorityManager;

    public PriorityQueueController(PriorityManager priorityManager) {
        this.priorityManager = priorityManager;
    }

    /**
     * Returns a snapshot list of all currently queued requests in exact deterministic priority order.
     */
    @GetMapping
    public ResponseEntity<List<EmergencyRequestResponseDTO>> getQueuedRequests() {
        List<EmergencyRequest> queued = priorityManager.getQueuedRequests();
        List<EmergencyRequestResponseDTO> dtos = queued.stream()
                .map(EmergencyRequestResponseDTO::fromEntity)
                .toList();
        return ResponseEntity.ok(dtos);
    }
}

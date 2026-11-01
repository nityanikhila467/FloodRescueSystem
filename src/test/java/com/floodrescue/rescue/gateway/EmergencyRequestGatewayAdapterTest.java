package com.floodrescue.rescue.gateway;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.RequestEvent;
import com.floodrescue.model.RescueRequest;
import com.floodrescue.model.Zone;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.priority.PriorityManager;
import com.floodrescue.repository.EmergencyRequestRepository;
import com.floodrescue.repository.HistoryRepository;
import com.floodrescue.rescue.gateway.impl.EmergencyRequestGatewayAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@DisplayName("Phase 2 & 3: EmergencyRequestGatewayAdapter Contract & Integration Tests")
class EmergencyRequestGatewayAdapterTest {

    private EmergencyRequestRepository requestRepository;
    private HistoryRepository historyRepository;
    private PriorityManager priorityManager;
    private EmergencyRequestGatewayAdapter adapter;

    @BeforeEach
    void setUp() {
        requestRepository = mock(EmergencyRequestRepository.class);
        historyRepository = mock(HistoryRepository.class);
        priorityManager = mock(PriorityManager.class);
        adapter = new EmergencyRequestGatewayAdapter(requestRepository, historyRepository, priorityManager);
    }

    @Test
    @DisplayName("Transition from QUEUED to ASSIGNED removes request from priority queue and logs audit event")
    void testTransitionFromQueuedToAssigned() {
        RescueRequest req = new RescueRequest();
        req.setRequestId(101L);
        req.setCorrelationId("CORR-101");
        req.setStatus(RequestStatus.QUEUED);
        req.setZone(new Zone("Zone A", "HIGH", 10000, 2.5));

        when(requestRepository.findById(101L)).thenReturn(Optional.of(req));
        when(requestRepository.save(any(EmergencyRequest.class))).thenAnswer(i -> i.getArgument(0));

        boolean success = adapter.transitionRequestStatus(101L, RequestStatus.ASSIGNED, "OFFICER_BOB", "Dispatched boat");

        assertTrue(success);
        assertEquals(RequestStatus.ASSIGNED, req.getStatus());

        // Verifies priority queue was explicitly cleaned
        verify(priorityManager).remove(101L);
        verify(requestRepository).save(req);

        // Verifies history event was recorded in Person 1's history table
        ArgumentCaptor<RequestEvent> eventCaptor = ArgumentCaptor.forClass(RequestEvent.class);
        verify(historyRepository).save(eventCaptor.capture());
        RequestEvent event = eventCaptor.getValue();
        assertEquals(101L, event.getRequestId());
        assertEquals("STATUS_CHANGE", event.getAction());
        assertEquals("QUEUED", event.getOldStatus());
        assertEquals("ASSIGNED", event.getNewStatus());
        assertEquals("OFFICER_BOB", event.getActor());
    }

    @Test
    @DisplayName("Transition of non-existent request fails gracefully")
    void testTransitionNonExistentRequest() {
        when(requestRepository.findById(999L)).thenReturn(Optional.empty());

        boolean success = adapter.transitionRequestStatus(999L, RequestStatus.ASSIGNED, "OFFICER_BOB", "Dispatched");
        assertFalse(success);
        verifyNoInteractions(priorityManager);
        verify(historyRepository, never()).save(any());
    }
}


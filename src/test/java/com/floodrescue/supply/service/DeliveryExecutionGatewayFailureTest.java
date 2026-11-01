package com.floodrescue.supply.service;

import com.floodrescue.model.FoodRequest;
import com.floodrescue.model.enums.RequestStatus;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.model.Zone;
import com.floodrescue.supply.domain.enums.DeliveryStatus;
import com.floodrescue.supply.domain.enums.DeliveryStopStatus;
import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.enums.VehicleType;
import com.floodrescue.supply.domain.model.DeliveryMission;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryRecord;
import com.floodrescue.supply.domain.model.DeliveryStop;
import com.floodrescue.supply.domain.model.DeliveryStopAllocation;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.domain.model.Depot;
import com.floodrescue.supply.domain.model.PlanDepotAllocation;
import com.floodrescue.supply.dto.RecordDeliveryRequestDTO;
import com.floodrescue.supply.gateway.SupplyRequestGateway;
import com.floodrescue.supply.repository.DeliveryAuditLogRepository;
import com.floodrescue.supply.repository.DeliveryMissionRepository;
import com.floodrescue.supply.repository.DeliveryPlanRepository;
import com.floodrescue.supply.repository.DeliveryRecordRepository;
import com.floodrescue.supply.repository.DeliveryStopAllocationRepository;
import com.floodrescue.supply.repository.DeliveryStopRepository;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import com.floodrescue.supply.repository.PlanDepotAllocationRepository;
import com.floodrescue.supply.service.impl.DeliveryExecutionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Finding 4 Regression Tests:
 * Verifies that when SupplyRequestGateway.transitionRequestStatus() returns false,
 * DeliveryExecutionServiceImpl never silently ignores the failure, but instead
 * immediately throws an IllegalStateException to guarantee transaction rollback.
 */
@ExtendWith(MockitoExtension.class)
class DeliveryExecutionGatewayFailureTest {

    @Mock
    private DeliveryMissionRepository deliveryMissionRepository;
    @Mock
    private DeliveryPlanRepository deliveryPlanRepository;
    @Mock
    private DeliveryStopRepository deliveryStopRepository;
    @Mock
    private DeliveryStopAllocationRepository deliveryStopAllocationRepository;
    @Mock
    private PlanDepotAllocationRepository planDepotAllocationRepository;
    @Mock
    private DeliveryRecordRepository deliveryRecordRepository;
    @Mock
    private DeliveryVehicleRepository deliveryVehicleRepository;
    @Mock
    private DepotInventoryService depotInventoryService;
    @Mock
    private SupplyRequestGateway supplyRequestGateway;
    @Mock
    private RoadNetworkService roadNetworkService;
    @Mock
    private DeliveryAuditLogRepository deliveryAuditLogRepository;

    @InjectMocks
    private DeliveryExecutionServiceImpl deliveryExecutionService;

    private DeliveryPlan plan;
    private DeliveryVehicle vehicle;
    private DeliveryStop stop;
    private DeliveryStopAllocation allocation;
    private FoodRequest foodRequest;
    private Zone zone;

    @BeforeEach
    void setUp() {
        zone = new Zone("Zone Test", "HIGH", 10000, 2.5);
        ReflectionTestUtils.setField(zone, "zoneId", 1);

        vehicle = new DeliveryVehicle("TRK-FAIL-01", VehicleType.MEDIUM_TRUCK, 3000.0, 15.0, true, true, "Fail Truck");
        ReflectionTestUtils.setField(vehicle, "vehicleId", 10L);

        plan = new DeliveryPlan();
        ReflectionTestUtils.setField(plan, "planId", 100L);
        plan.setNotes("Test Fail Plan");
        plan.setApprovalStatus(PlanApprovalStatus.APPROVED);
        plan.setAssignedVehicle(vehicle);

        stop = new DeliveryStop(plan, 1, zone, DeliveryStopStatus.PENDING, null, "Test Stop");
        ReflectionTestUtils.setField(stop, "stopId", 200L);

        allocation = new DeliveryStopAllocation(stop, 501L, SupplyItemType.FOOD_RATIONS, 100.0, 100.0, "packets", "Test Allocation");
        ReflectionTestUtils.setField(allocation, "allocationId", 300L);

        foodRequest = new FoodRequest(100, 4, "Emergency Rations");
        ReflectionTestUtils.setField(foodRequest, "requestId", 501L);
        foodRequest.setZone(zone);
        foodRequest.setStatus(RequestStatus.QUEUED);
        foodRequest.setSeverity(Severity.HIGH);
    }

    @Test
    @DisplayName("Finding 4 - Dispatch: Throws IllegalStateException when gateway fails to transition request to ASSIGNED")
    void testDispatchThrowsWhenGatewayTransitionFails() {
        Depot depot = new Depot("Depot Test", "Address", zone, true);
        ReflectionTestUtils.setField(depot, "depotId", 11L);
        PlanDepotAllocation pda = new PlanDepotAllocation(plan, depot, SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        pda.setReserved(true);

        when(deliveryPlanRepository.findById(100L)).thenReturn(Optional.of(plan));
        when(deliveryMissionRepository.findByDeliveryPlanPlanId(100L)).thenReturn(Optional.empty());
        when(deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(100L)).thenReturn(List.of(stop));
        when(planDepotAllocationRepository.findByDeliveryPlanPlanId(100L)).thenReturn(List.of(pda));
        when(roadNetworkService.findShortestPath(anyString(), anyString())).thenReturn(new RoadNetworkService.PathResult(true, List.of("A", "B"), List.of("SEG-1"), 5.0, 10.0, "OK"));
        when(deliveryStopAllocationRepository.findByDeliveryStopStopId(200L)).thenReturn(List.of(allocation));
        when(supplyRequestGateway.getRequestById(501L)).thenReturn(Optional.of(foodRequest));
        when(supplyRequestGateway.getSupplyItemType(foodRequest)).thenReturn(SupplyItemType.FOOD_RATIONS);
        when(supplyRequestGateway.getCanonicalRequiredQuantity(foodRequest)).thenReturn(100.0);
        when(deliveryRecordRepository.findByRequestIdAndSupplyItemType(501L, SupplyItemType.FOOD_RATIONS)).thenReturn(Collections.emptyList());
        when(deliveryMissionRepository.findAll()).thenReturn(Collections.emptyList());

        when(deliveryMissionRepository.save(any(DeliveryMission.class))).thenAnswer(inv -> {
            DeliveryMission m = inv.getArgument(0);
            ReflectionTestUtils.setField(m, "missionId", 999L);
            return m;
        });

        // Gateway returns false on transition to ASSIGNED
        when(supplyRequestGateway.transitionRequestStatus(eq(501L), eq(RequestStatus.ASSIGNED), anyString(), anyString()))
                .thenReturn(false);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.dispatchPlan(100L, "TEST_OFFICER", "Dispatch Fail Test"));

        assertTrue(ex.getMessage().contains("Failed to transition Request #501 to ASSIGNED"));
    }

    @Test
    @DisplayName("Finding 4 - Stop Arrival: Throws IllegalStateException when gateway fails to transition request to IN_PROGRESS")
    void testStopArrivalThrowsWhenGatewayTransitionFails() {
        DeliveryMission mission = new DeliveryMission(plan, "Active Mission");
        ReflectionTestUtils.setField(mission, "missionId", 999L);
        mission.dispatch();

        stop.setStatus(DeliveryStopStatus.PENDING);

        when(deliveryMissionRepository.findById(999L)).thenReturn(Optional.of(mission));
        when(deliveryStopRepository.findById(200L)).thenReturn(Optional.of(stop));
        when(deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(100L)).thenReturn(List.of(stop));
        when(deliveryStopAllocationRepository.findByDeliveryStopStopId(200L)).thenReturn(List.of(allocation));
        when(supplyRequestGateway.getRequestById(501L)).thenReturn(Optional.of(foodRequest));

        // Gateway returns false on transition to IN_PROGRESS
        when(supplyRequestGateway.transitionRequestStatus(eq(501L), eq(RequestStatus.IN_PROGRESS), anyString(), anyString()))
                .thenReturn(false);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.markStopArrived(999L, 200L, "TEST_OPERATOR"));

        assertTrue(ex.getMessage().contains("Failed to transition Request #501 from QUEUED to IN_PROGRESS"));
    }

    @Test
    @DisplayName("Finding 4 - Record Delivery: Throws IllegalStateException when gateway fails to transition fully delivered request to RESOLVED")
    void testRecordDeliveryThrowsWhenGatewayTransitionToResolvedFails() {
        DeliveryMission mission = new DeliveryMission(plan, "Active Mission");
        ReflectionTestUtils.setField(mission, "missionId", 999L);
        mission.dispatch();

        stop.setStatus(DeliveryStopStatus.ARRIVED);

        Depot depot = new Depot("Depot Test", "Address", zone, true);
        ReflectionTestUtils.setField(depot, "depotId", 11L);

        PlanDepotAllocation pda = new PlanDepotAllocation(plan, depot, SupplyItemType.FOOD_RATIONS, 100.0, "packets");
        pda.setReserved(true);

        when(deliveryMissionRepository.findById(999L)).thenReturn(Optional.of(mission));
        when(deliveryStopRepository.findById(200L)).thenReturn(Optional.of(stop));
        when(deliveryStopAllocationRepository.findByDeliveryStopStopId(200L)).thenReturn(List.of(allocation));
        when(deliveryRecordRepository.findByDeliveryStopStopId(200L)).thenReturn(Collections.emptyList());
        when(supplyRequestGateway.getRequestById(501L)).thenReturn(Optional.of(foodRequest));
        when(supplyRequestGateway.getCanonicalRequiredQuantity(foodRequest)).thenReturn(100.0);
        when(supplyRequestGateway.getCanonicalRequiredQuantity(foodRequest)).thenReturn(100.0);
        when(deliveryRecordRepository.findByRequestIdAndSupplyItemType(501L, SupplyItemType.FOOD_RATIONS)).thenReturn(Collections.emptyList());
        when(planDepotAllocationRepository.findByDeliveryPlanPlanId(100L)).thenReturn(List.of(pda));

        // Gateway returns false on transition to RESOLVED
        when(supplyRequestGateway.transitionRequestStatus(eq(501L), eq(RequestStatus.RESOLVED), anyString(), anyString()))
                .thenReturn(false);

        RecordDeliveryRequestDTO recordDTO = new RecordDeliveryRequestDTO(501L, SupplyItemType.FOOD_RATIONS, 100.0, "OP", "Drop");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.recordDelivery(999L, 200L, recordDTO));

        assertTrue(ex.getMessage().contains("Failed to transition Request #501 to RESOLVED"));
    }

    @Test
    @DisplayName("Finding 4 - Stop Failure: Throws IllegalStateException when gateway fails to return request to QUEUED")
    void testMarkStopFailedThrowsWhenGatewayReturnToQueuedFails() {
        DeliveryMission mission = new DeliveryMission(plan, "Active Mission");
        ReflectionTestUtils.setField(mission, "missionId", 999L);
        mission.dispatch();

        stop.setStatus(DeliveryStopStatus.ARRIVED);

        when(deliveryMissionRepository.findById(999L)).thenReturn(Optional.of(mission));
        when(deliveryStopRepository.findById(200L)).thenReturn(Optional.of(stop));
        when(deliveryStopAllocationRepository.findByDeliveryStopStopId(200L)).thenReturn(List.of(allocation));
        when(deliveryRecordRepository.findByDeliveryStopStopId(200L)).thenReturn(Collections.emptyList());
        when(supplyRequestGateway.getRequestById(501L)).thenReturn(Optional.of(foodRequest));
        when(supplyRequestGateway.getCanonicalRequiredQuantity(foodRequest)).thenReturn(100.0);

        // Gateway returns false on transition to QUEUED
        when(supplyRequestGateway.transitionRequestStatus(eq(501L), eq(RequestStatus.QUEUED), anyString(), anyString()))
                .thenReturn(false);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.markStopFailed(999L, 200L, "Bridge Collapsed", "OFFICER"));

        assertTrue(ex.getMessage().contains("Failed to return Request #501 to QUEUED upon failure of Stop #1"));
    }

    @Test
    @DisplayName("Finding 4 - Mission Completion: Throws IllegalStateException when gateway fails to return partially fulfilled request to QUEUED")
    void testCompleteMissionThrowsWhenGatewayReturnToQueuedFails() {
        DeliveryMission mission = new DeliveryMission(plan, "Active Mission");
        ReflectionTestUtils.setField(mission, "missionId", 999L);
        mission.dispatch();

        stop.setStatus(DeliveryStopStatus.DELIVERED);

        when(deliveryMissionRepository.findById(999L)).thenReturn(Optional.of(mission));
        when(deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(100L)).thenReturn(List.of(stop));
        when(deliveryStopAllocationRepository.findByDeliveryStopStopId(200L)).thenReturn(List.of(allocation));
        when(supplyRequestGateway.getRequestById(501L)).thenReturn(Optional.of(foodRequest));
        when(supplyRequestGateway.getSupplyItemType(foodRequest)).thenReturn(SupplyItemType.FOOD_RATIONS);
        when(supplyRequestGateway.getCanonicalRequiredQuantity(foodRequest)).thenReturn(100.0);

        // Only 40 delivered, so 60 remains outstanding
        DeliveryRecord rec = new DeliveryRecord(mission, stop, 501L, SupplyItemType.FOOD_RATIONS, 100.0, 40.0, "OP", "Partial");
        when(deliveryRecordRepository.findByRequestIdAndSupplyItemType(501L, SupplyItemType.FOOD_RATIONS)).thenReturn(List.of(rec));
        when(deliveryMissionRepository.findAll()).thenReturn(List.of(mission)); // No other active missions

        // Gateway returns false on return to QUEUED
        when(supplyRequestGateway.transitionRequestStatus(eq(501L), eq(RequestStatus.QUEUED), anyString(), anyString()))
                .thenReturn(false);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.completeMission(999L, "OFFICER"));

        assertTrue(ex.getMessage().contains("Failed to return partially fulfilled Request #501 to QUEUED upon completion of Mission #999"));
    }

    @Test
    @DisplayName("Finding 4 - Mission Cancellation: Throws IllegalStateException when gateway fails to return request to QUEUED")
    void testCancelMissionThrowsWhenGatewayReturnToQueuedFails() {
        DeliveryMission mission = new DeliveryMission(plan, "Active Mission");
        ReflectionTestUtils.setField(mission, "missionId", 999L);
        mission.dispatch();

        when(deliveryMissionRepository.findById(999L)).thenReturn(Optional.of(mission));
        when(deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(100L)).thenReturn(List.of(stop));
        when(deliveryStopAllocationRepository.findByDeliveryStopStopId(200L)).thenReturn(List.of(allocation));
        when(supplyRequestGateway.getRequestById(501L)).thenReturn(Optional.of(foodRequest));

        // Gateway returns false on return to QUEUED
        when(supplyRequestGateway.transitionRequestStatus(eq(501L), eq(RequestStatus.QUEUED), anyString(), anyString()))
                .thenReturn(false);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                deliveryExecutionService.cancelMission(999L, "Weather Emergency", "OFFICER"));

        assertTrue(ex.getMessage().contains("Failed to return Request #501 to QUEUED upon cancellation of Mission #999"));
    }
}

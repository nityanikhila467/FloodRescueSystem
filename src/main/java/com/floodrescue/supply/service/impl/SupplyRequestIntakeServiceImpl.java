package com.floodrescue.supply.service.impl;

import com.floodrescue.model.EmergencyRequest;
import com.floodrescue.model.enums.Severity;
import com.floodrescue.supply.domain.enums.DeliveryStopStatus;
import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryRecord;
import com.floodrescue.supply.domain.model.DeliveryStop;
import com.floodrescue.supply.domain.model.DeliveryStopAllocation;
import com.floodrescue.supply.domain.model.DepotInventory;
import com.floodrescue.supply.dto.EligibleSupplyRequestDTO;
import com.floodrescue.supply.gateway.SupplyRequestGateway;
import com.floodrescue.supply.repository.DeliveryRecordRepository;
import com.floodrescue.supply.repository.DeliveryStopAllocationRepository;
import com.floodrescue.supply.service.DepotInventoryService;
import com.floodrescue.supply.service.SupplyRequestIntakeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Implementation of SupplyRequestIntakeService.
 * Converts canonical EmergencyRequests into read-only logistics planning views.
 * Computes delivered quantities from Person 3 delivery records and checks active depot stock.
 */
@Service
@Transactional(readOnly = true)
public class SupplyRequestIntakeServiceImpl implements SupplyRequestIntakeService {

    private static final Logger log = LoggerFactory.getLogger(SupplyRequestIntakeServiceImpl.class);

    private final SupplyRequestGateway supplyRequestGateway;
    private final DeliveryRecordRepository deliveryRecordRepository;
    private final DeliveryStopAllocationRepository deliveryStopAllocationRepository;
    private final DepotInventoryService depotInventoryService;

    public SupplyRequestIntakeServiceImpl(SupplyRequestGateway supplyRequestGateway,
                                          DeliveryRecordRepository deliveryRecordRepository,
                                          DeliveryStopAllocationRepository deliveryStopAllocationRepository,
                                          DepotInventoryService depotInventoryService) {
        this.supplyRequestGateway = supplyRequestGateway;
        this.deliveryRecordRepository = deliveryRecordRepository;
        this.deliveryStopAllocationRepository = deliveryStopAllocationRepository;
        this.depotInventoryService = depotInventoryService;
    }

    @Override
    public List<EligibleSupplyRequestDTO> getEligibleSupplyRequests() {
        return getEligibleSupplyRequests(null, null, null);
    }

    @Override
    public List<EligibleSupplyRequestDTO> getEligibleSupplyRequests(Integer zoneId,
                                                                   SupplyItemType supplyItemType,
                                                                   Severity severity) {
        List<EmergencyRequest> rawRequests = supplyRequestGateway.getAllEligibleSupplyRequests();
        List<EligibleSupplyRequestDTO> result = new ArrayList<>();
        Set<Long> processedIds = new HashSet<>();

        for (EmergencyRequest request : rawRequests) {
            if (request == null || request.getRequestId() == null) continue;
            if (processedIds.contains(request.getRequestId())) continue;

            SupplyItemType itemType = supplyRequestGateway.getSupplyItemType(request);
            if (itemType == null) continue;

            // Apply filter: supplyItemType
            if (supplyItemType != null && itemType != supplyItemType) {
                continue;
            }

            // Apply filter: zoneId
            if (zoneId != null && (request.getZone() == null || !zoneId.equals(request.getZone().getZoneId()))) {
                continue;
            }

            // Apply filter: severity
            if (severity != null && request.getSeverity() != severity) {
                continue;
            }

            double originalRequired = supplyRequestGateway.getCanonicalRequiredQuantity(request);
            double delivered = getDeliveredQuantity(request.getRequestId(), itemType);
            double remainingDemand = getRemainingDemand(request.getRequestId());

            // Exclude requests with zero remaining allocatable demand
            if (remainingDemand <= 0.0) {
                log.debug("Request #{} has no remaining allocatable demand (Delivered: {}, Required: {}). Excluding from intake.",
                        request.getRequestId(), delivered, originalRequired);
                continue;
            }

            // Compute available stock across active depots for this supply item
            double availableStock = depotInventoryService.getStockByItemType(itemType).stream()
                    .filter(inv -> inv.getDepot() != null && inv.getDepot().isActive())
                    .mapToDouble(DepotInventory::getAvailableQuantity)
                    .sum();

            boolean hasSufficientStock = availableStock >= remainingDemand;

            EligibleSupplyRequestDTO dto = new EligibleSupplyRequestDTO(
                    request.getRequestId(),
                    request.getCorrelationId(),
                    request.getZone() != null ? request.getZone().getZoneId() : null,
                    request.getZone() != null ? request.getZone().getZoneName() : null,
                    request.getRequestType(),
                    itemType,
                    request.getSeverity(),
                    request.getStatus(),
                    originalRequired,
                    delivered,
                    remainingDemand,
                    availableStock,
                    hasSufficientStock,
                    itemType.getDefaultUnit(),
                    request.getCreatedAt(),
                    request.getDescription()
            );

            result.add(dto);
            processedIds.add(request.getRequestId());
        }

        return result;
    }

    @Override
    public Optional<EligibleSupplyRequestDTO> getEligibleRequestById(Long requestId) {
        if (requestId == null) return Optional.empty();

        Optional<EmergencyRequest> opt = supplyRequestGateway.getRequestById(requestId);
        if (opt.isEmpty()) return Optional.empty();

        EmergencyRequest request = opt.get();
        if (!supplyRequestGateway.isEligibleSupplyRequest(request)) {
            return Optional.empty();
        }

        SupplyItemType itemType = supplyRequestGateway.getSupplyItemType(request);
        if (itemType == null) return Optional.empty();

        double originalRequired = supplyRequestGateway.getCanonicalRequiredQuantity(request);
        double delivered = getDeliveredQuantity(request.getRequestId(), itemType);
        double remainingDemand = getRemainingDemand(request.getRequestId());

        if (remainingDemand <= 0.0) {
            return Optional.empty();
        }

        double availableStock = depotInventoryService.getStockByItemType(itemType).stream()
                .filter(inv -> inv.getDepot() != null && inv.getDepot().isActive())
                .mapToDouble(DepotInventory::getAvailableQuantity)
                .sum();

        boolean hasSufficientStock = availableStock >= remainingDemand;

        return Optional.of(new EligibleSupplyRequestDTO(
                request.getRequestId(),
                request.getCorrelationId(),
                request.getZone() != null ? request.getZone().getZoneId() : null,
                request.getZone() != null ? request.getZone().getZoneName() : null,
                request.getRequestType(),
                itemType,
                request.getSeverity(),
                request.getStatus(),
                originalRequired,
                delivered,
                remainingDemand,
                availableStock,
                hasSufficientStock,
                itemType.getDefaultUnit(),
                request.getCreatedAt(),
                request.getDescription()
        ));
    }

    @Override
    public double getDeliveredQuantity(Long requestId, SupplyItemType itemType) {
        if (requestId == null) return 0.0;
        List<DeliveryRecord> records = (itemType != null)
                ? deliveryRecordRepository.findByRequestIdAndSupplyItemType(requestId, itemType)
                : deliveryRecordRepository.findByRequestId(requestId);

        return records.stream()
                .mapToDouble(DeliveryRecord::getActualDeliveredQuantity)
                .sum();
    }

    @Override
    public double getReservedQuantity(Long requestId, SupplyItemType itemType) {
        return getReservedQuantity(requestId, itemType, null);
    }

    @Override
    public double getReservedQuantity(Long requestId, SupplyItemType itemType, Long excludePlanId) {
        if (requestId == null) return 0.0;

        List<DeliveryStopAllocation> allocations = deliveryStopAllocationRepository.findByRequestId(requestId);

        return allocations.stream()
                .filter(alloc -> itemType == null || alloc.getSupplyItemType() == itemType)
                .filter(alloc -> alloc.getDeliveryStop() != null && alloc.getDeliveryStop().getDeliveryPlan() != null)
                .filter(alloc -> {
                    DeliveryPlan plan = alloc.getDeliveryStop().getDeliveryPlan();
                    if (excludePlanId != null && excludePlanId.equals(plan.getPlanId())) {
                        return false;
                    }
                    // Only count active approved plans where allocations are actively reserved
                    return plan.getApprovalStatus() == PlanApprovalStatus.APPROVED;
                })
                .mapToDouble(alloc -> {
                    DeliveryStop stop = alloc.getDeliveryStop();
                    if (stop == null) return 0.0;
                    DeliveryStopStatus status = stop.getStatus();
                    // Exclude allocations belonging to terminal/failed stops
                    if (status == DeliveryStopStatus.FAILED || status == DeliveryStopStatus.DELIVERED) {
                        return 0.0;
                    }
                    if (status == DeliveryStopStatus.ARRIVED) {
                        // At an arrived stop, undelivered allocation is allocated minus verified drops at this stop
                        List<DeliveryRecord> stopRecords = deliveryRecordRepository.findByDeliveryStopStopId(stop.getStopId());
                        double deliveredAtStop = stopRecords.stream()
                                .filter(r -> requestId.equals(r.getRequestId()))
                                .filter(r -> itemType == null || r.getSupplyItemType() == itemType)
                                .mapToDouble(DeliveryRecord::getActualDeliveredQuantity)
                                .sum();
                        return Math.max(0.0, alloc.getAllocatedQuantity() - deliveredAtStop);
                    }
                    return alloc.getAllocatedQuantity();
                })
                .sum();
    }

    @Override
    public double getRemainingDemand(Long requestId) {
        return getRemainingDemand(requestId, null);
    }

    @Override
    public double getRemainingDemand(Long requestId, Long excludePlanId) {
        if (requestId == null) return 0.0;
        Optional<EmergencyRequest> opt = supplyRequestGateway.getRequestById(requestId);
        if (opt.isEmpty()) return 0.0;

        EmergencyRequest request = opt.get();
        double original = supplyRequestGateway.getCanonicalRequiredQuantity(request);
        SupplyItemType itemType = supplyRequestGateway.getSupplyItemType(request);
        double delivered = getDeliveredQuantity(requestId, itemType);
        double reserved = getReservedQuantity(requestId, itemType, excludePlanId);

        return Math.max(0.0, original - delivered - reserved);
    }
}


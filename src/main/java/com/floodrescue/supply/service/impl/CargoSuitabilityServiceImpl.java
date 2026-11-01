package com.floodrescue.supply.service.impl;

import com.floodrescue.supply.domain.enums.PlanApprovalStatus;
import com.floodrescue.supply.domain.enums.SupplyItemType;
import com.floodrescue.supply.domain.model.DeliveryPlan;
import com.floodrescue.supply.domain.model.DeliveryStop;
import com.floodrescue.supply.domain.model.DeliveryStopAllocation;
import com.floodrescue.supply.domain.model.DeliveryVehicle;
import com.floodrescue.supply.domain.value.CargoLoad;
import com.floodrescue.supply.dto.CargoSuitabilityResultDTO;
import com.floodrescue.supply.repository.DeliveryPlanRepository;
import com.floodrescue.supply.repository.DeliveryStopAllocationRepository;
import com.floodrescue.supply.repository.DeliveryStopRepository;
import com.floodrescue.supply.repository.DeliveryVehicleRepository;
import com.floodrescue.supply.service.CargoSuitabilityService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Implementation of CargoSuitabilityService.
 * Enforces dual constraints: vehicle gross cargo weight (kg) and volumetric capacity (m³).
 */
@Service
@Transactional(readOnly = true)
public class CargoSuitabilityServiceImpl implements CargoSuitabilityService {

    private final DeliveryPlanRepository deliveryPlanRepository;
    private final DeliveryVehicleRepository deliveryVehicleRepository;
    private final DeliveryStopRepository deliveryStopRepository;
    private final DeliveryStopAllocationRepository deliveryStopAllocationRepository;

    public CargoSuitabilityServiceImpl(DeliveryPlanRepository deliveryPlanRepository,
                                       DeliveryVehicleRepository deliveryVehicleRepository,
                                       DeliveryStopRepository deliveryStopRepository,
                                       DeliveryStopAllocationRepository deliveryStopAllocationRepository) {
        this.deliveryPlanRepository = deliveryPlanRepository;
        this.deliveryVehicleRepository = deliveryVehicleRepository;
        this.deliveryStopRepository = deliveryStopRepository;
        this.deliveryStopAllocationRepository = deliveryStopAllocationRepository;
    }

    @Override
    public CargoLoad calculatePlanCargoLoad(DeliveryPlan plan) {
        if (plan == null) {
            return CargoLoad.empty();
        }

        List<DeliveryStopAllocation> allocations = new ArrayList<>();

        if (plan.getPlanId() != null) {
            List<DeliveryStop> stops = deliveryStopRepository.findByDeliveryPlanPlanIdOrderByStopSequenceAsc(plan.getPlanId());
            for (DeliveryStop stop : stops) {
                allocations.addAll(deliveryStopAllocationRepository.findByDeliveryStopStopId(stop.getStopId()));
            }
        } else if (plan.getStops() != null) {
            for (DeliveryStop stop : plan.getStops()) {
                if (stop.getAllocations() != null) {
                    allocations.addAll(stop.getAllocations());
                }
            }
        }

        if (allocations.isEmpty()) {
            return CargoLoad.empty();
        }

        int foodPackets = 0;
        double waterLitres = 0.0;
        int medicalKits = 0;

        for (DeliveryStopAllocation alloc : allocations) {
            double qty = alloc.getAllocatedQuantity();
            if (qty <= 0.0) continue;

            if (alloc.getSupplyItemType() == SupplyItemType.FOOD_RATIONS) {
                foodPackets += (int) Math.round(qty);
            } else if (alloc.getSupplyItemType() == SupplyItemType.POTABLE_WATER) {
                waterLitres += qty;
            } else if (alloc.getSupplyItemType() == SupplyItemType.MEDICAL_KIT) {
                medicalKits += (int) Math.round(qty);
            }
        }

        return CargoLoad.compute(foodPackets, waterLitres, medicalKits);
    }

    @Override
    public CargoSuitabilityResultDTO checkSuitability(Long planId, Long vehicleId) {
        if (planId == null) {
            throw new IllegalArgumentException("Plan ID cannot be null");
        }
        if (vehicleId == null) {
            throw new IllegalArgumentException("Vehicle ID cannot be null");
        }

        DeliveryPlan plan = deliveryPlanRepository.findById(planId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery plan not found with ID: " + planId));

        DeliveryVehicle vehicle = deliveryVehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery vehicle not found with ID: " + vehicleId));

        return checkSuitability(plan, vehicle);
    }

    @Override
    public CargoSuitabilityResultDTO checkSuitability(DeliveryPlan plan, DeliveryVehicle vehicle) {
        if (plan == null) {
            throw new IllegalArgumentException("Delivery plan cannot be null");
        }
        if (vehicle == null) {
            throw new IllegalArgumentException("Delivery vehicle cannot be null");
        }

        CargoLoad load = calculatePlanCargoLoad(plan);
        double totalWeightKg = load.getTotalWeightKg();
        double totalVolumeM3 = load.getTotalVolumeM3();

        double maxWeightKg = vehicle.getMaxCargoWeightKg();
        double maxVolumeM3 = vehicle.getMaxCargoVolumeM3();

        boolean weightFit = totalWeightKg <= maxWeightKg;
        boolean volumeFit = totalVolumeM3 <= maxVolumeM3;

        double weightUtil = maxWeightKg > 0.0 ? (totalWeightKg / maxWeightKg) * 100.0 : 0.0;
        double volumeUtil = maxVolumeM3 > 0.0 ? (totalVolumeM3 / maxVolumeM3) * 100.0 : 0.0;

        boolean suitable = weightFit && volumeFit;
        String rejectionReason = null;

        if (!weightFit && !volumeFit) {
            rejectionReason = String.format("Both cargo weight (%.1f kg / max %.1f kg) and volume (%.3f m³ / max %.3f m³) exceed vehicle capacity",
                    totalWeightKg, maxWeightKg, totalVolumeM3, maxVolumeM3);
        } else if (!weightFit) {
            rejectionReason = String.format("Cargo weight (%.1f kg) exceeds vehicle maximum weight capacity (%.1f kg)",
                    totalWeightKg, maxWeightKg);
        } else if (!volumeFit) {
            rejectionReason = String.format("Cargo volume (%.3f m³) exceeds vehicle maximum volumetric capacity (%.3f m³)",
                    totalVolumeM3, maxVolumeM3);
        }

        // Check if vehicle is already assigned to another active approved plan
        List<DeliveryPlan> otherPlans = deliveryPlanRepository.findAll().stream()
                .filter(p -> p.getApprovalStatus() == PlanApprovalStatus.APPROVED)
                .filter(p -> p.getAssignedVehicle() != null && vehicle.getVehicleId() != null && vehicle.getVehicleId().equals(p.getAssignedVehicle().getVehicleId()))
                .filter(p -> plan.getPlanId() == null || !plan.getPlanId().equals(p.getPlanId()))
                .toList();

        if (!otherPlans.isEmpty()) {
            suitable = false;
            String conflict = "Vehicle is already assigned to active DeliveryPlan #" + otherPlans.get(0).getPlanId();
            rejectionReason = (rejectionReason != null) ? rejectionReason + "; " + conflict : conflict;
        }

        return new CargoSuitabilityResultDTO(
                plan.getPlanId(),
                vehicle.getVehicleId(),
                vehicle.getRegistrationNumber(),
                vehicle.getVehicleType() != null ? vehicle.getVehicleType().name() : null,
                suitable,
                weightFit,
                volumeFit,
                totalWeightKg,
                maxWeightKg,
                Math.round(weightUtil * 10.0) / 10.0,
                totalVolumeM3,
                maxVolumeM3,
                Math.round(volumeUtil * 10.0) / 10.0,
                load.getFoodPackets(),
                load.getWaterLitres(),
                load.getMedicalKits(),
                rejectionReason
        );
    }
}

package com.floodrescue.supply.dto;

/**
 * DTO providing a comprehensive cargo suitability assessment of a DeliveryVehicle
 * against the aggregated payload of a DeliveryPlan.
 */
public class CargoSuitabilityResultDTO {

    private Long planId;
    private Long vehicleId;
    private String vehicleRegistration;
    private String vehicleType;
    private boolean suitable;
    private boolean weightFit;
    private boolean volumeFit;
    private double totalCargoWeightKg;
    private double maxVehicleWeightKg;
    private double weightUtilizationPercent;
    private double totalCargoVolumeM3;
    private double maxVehicleVolumeM3;
    private double volumeUtilizationPercent;
    private int foodPackets;
    private double waterLitres;
    private int medicalKits;
    private String rejectionReason;

    public CargoSuitabilityResultDTO() {
    }

    public CargoSuitabilityResultDTO(Long planId, Long vehicleId, String vehicleRegistration, String vehicleType,
                                    boolean suitable, boolean weightFit, boolean volumeFit,
                                    double totalCargoWeightKg, double maxVehicleWeightKg, double weightUtilizationPercent,
                                    double totalCargoVolumeM3, double maxVehicleVolumeM3, double volumeUtilizationPercent,
                                    int foodPackets, double waterLitres, int medicalKits, String rejectionReason) {
        this.planId = planId;
        this.vehicleId = vehicleId;
        this.vehicleRegistration = vehicleRegistration;
        this.vehicleType = vehicleType;
        this.suitable = suitable;
        this.weightFit = weightFit;
        this.volumeFit = volumeFit;
        this.totalCargoWeightKg = totalCargoWeightKg;
        this.maxVehicleWeightKg = maxVehicleWeightKg;
        this.weightUtilizationPercent = weightUtilizationPercent;
        this.totalCargoVolumeM3 = totalCargoVolumeM3;
        this.maxVehicleVolumeM3 = maxVehicleVolumeM3;
        this.volumeUtilizationPercent = volumeUtilizationPercent;
        this.foodPackets = foodPackets;
        this.waterLitres = waterLitres;
        this.medicalKits = medicalKits;
        this.rejectionReason = rejectionReason;
    }

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
    }

    public Long getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(Long vehicleId) {
        this.vehicleId = vehicleId;
    }

    public String getVehicleRegistration() {
        return vehicleRegistration;
    }

    public void setVehicleRegistration(String vehicleRegistration) {
        this.vehicleRegistration = vehicleRegistration;
    }

    public String getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(String vehicleType) {
        this.vehicleType = vehicleType;
    }

    public boolean isSuitable() {
        return suitable;
    }

    public void setSuitable(boolean suitable) {
        this.suitable = suitable;
    }

    public boolean isWeightFit() {
        return weightFit;
    }

    public void setWeightFit(boolean weightFit) {
        this.weightFit = weightFit;
    }

    public boolean isVolumeFit() {
        return volumeFit;
    }

    public void setVolumeFit(boolean volumeFit) {
        this.volumeFit = volumeFit;
    }

    public double getTotalCargoWeightKg() {
        return totalCargoWeightKg;
    }

    public void setTotalCargoWeightKg(double totalCargoWeightKg) {
        this.totalCargoWeightKg = totalCargoWeightKg;
    }

    public double getMaxVehicleWeightKg() {
        return maxVehicleWeightKg;
    }

    public void setMaxVehicleWeightKg(double maxVehicleWeightKg) {
        this.maxVehicleWeightKg = maxVehicleWeightKg;
    }

    public double getWeightUtilizationPercent() {
        return weightUtilizationPercent;
    }

    public void setWeightUtilizationPercent(double weightUtilizationPercent) {
        this.weightUtilizationPercent = weightUtilizationPercent;
    }

    public double getTotalCargoVolumeM3() {
        return totalCargoVolumeM3;
    }

    public void setTotalCargoVolumeM3(double totalCargoVolumeM3) {
        this.totalCargoVolumeM3 = totalCargoVolumeM3;
    }

    public double getMaxVehicleVolumeM3() {
        return maxVehicleVolumeM3;
    }

    public void setMaxVehicleVolumeM3(double maxVehicleVolumeM3) {
        this.maxVehicleVolumeM3 = maxVehicleVolumeM3;
    }

    public double getVolumeUtilizationPercent() {
        return volumeUtilizationPercent;
    }

    public void setVolumeUtilizationPercent(double volumeUtilizationPercent) {
        this.volumeUtilizationPercent = volumeUtilizationPercent;
    }

    public int getFoodPackets() {
        return foodPackets;
    }

    public void setFoodPackets(int foodPackets) {
        this.foodPackets = foodPackets;
    }

    public double getWaterLitres() {
        return waterLitres;
    }

    public void setWaterLitres(double waterLitres) {
        this.waterLitres = waterLitres;
    }

    public int getMedicalKits() {
        return medicalKits;
    }

    public void setMedicalKits(int medicalKits) {
        this.medicalKits = medicalKits;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }
}


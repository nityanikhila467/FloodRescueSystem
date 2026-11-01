package com.floodrescue.dto.report;

import com.floodrescue.model.enums.RequestType;

import java.util.HashSet;
import java.util.Set;

/**
 * Composite DTO representing an emergency submission that may contain multiple emergency needs.
 * Reference: SRS Section 1.2, 3.1 (F2, F4), Master Prompt Section 4.5
 */
public class EmergencyReportDTO {

    private Integer zoneId;
    private String contactName;
    private String contactPhone;
    private String description;
    private Integer peopleAffected;
    private boolean immediateDanger = false;

    private Set<RequestType> selectedTypes = new HashSet<>();

    private MedicalNeedDTO medicalDetails;
    private FoodNeedDTO foodDetails;
    private WaterNeedDTO waterDetails;
    private RescueNeedDTO rescueDetails;
    private EvacuationNeedDTO evacuationDetails;

    public EmergencyReportDTO() {
    }

    public Integer getZoneId() {
        return zoneId;
    }

    public void setZoneId(Integer zoneId) {
        this.zoneId = zoneId;
    }

    public String getContactName() {
        return contactName;
    }

    public void setContactName(String contactName) {
        this.contactName = contactName;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public void setContactPhone(String contactPhone) {
        this.contactPhone = contactPhone;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getPeopleAffected() {
        return peopleAffected;
    }

    public void setPeopleAffected(Integer peopleAffected) {
        this.peopleAffected = peopleAffected;
    }

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    public void setImmediateDanger(boolean immediateDanger) {
        this.immediateDanger = immediateDanger;
    }

    public Set<RequestType> getSelectedTypes() {
        return selectedTypes;
    }

    public void setSelectedTypes(Set<RequestType> selectedTypes) {
        this.selectedTypes = selectedTypes != null ? selectedTypes : new HashSet<>();
    }

    public MedicalNeedDTO getMedicalDetails() {
        return medicalDetails;
    }

    public void setMedicalDetails(MedicalNeedDTO medicalDetails) {
        this.medicalDetails = medicalDetails;
    }

    public FoodNeedDTO getFoodDetails() {
        return foodDetails;
    }

    public void setFoodDetails(FoodNeedDTO foodDetails) {
        this.foodDetails = foodDetails;
    }

    public WaterNeedDTO getWaterDetails() {
        return waterDetails;
    }

    public void setWaterDetails(WaterNeedDTO waterDetails) {
        this.waterDetails = waterDetails;
    }

    public RescueNeedDTO getRescueDetails() {
        return rescueDetails;
    }

    public void setRescueDetails(RescueNeedDTO rescueDetails) {
        this.rescueDetails = rescueDetails;
    }

    public EvacuationNeedDTO getEvacuationDetails() {
        return evacuationDetails;
    }

    public void setEvacuationDetails(EvacuationNeedDTO evacuationDetails) {
        this.evacuationDetails = evacuationDetails;
    }
}

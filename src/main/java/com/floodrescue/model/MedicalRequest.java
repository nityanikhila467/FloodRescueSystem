package com.floodrescue.model;

import com.floodrescue.model.enums.RequestType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * Medical emergency request subtype.
 * Subclass columns must allow NULL in SINGLE_TABLE inheritance.
 */
@Entity
@DiscriminatorValue("MEDICAL")
public class MedicalRequest extends EmergencyRequest {

    @Column(name = "critical_patients")
    private int criticalPatients = 0;

    @Column(name = "patients")
    private int patients = 0;

    @Column(name = "medical_kits_required")
    private int medicalKitsRequired = 1;

    @Column(name = "medical_condition")
    private String medicalCondition;

    public MedicalRequest() {
        super(RequestType.MEDICAL);
    }

    public MedicalRequest(int criticalPatients, int patients, int medicalKitsRequired, String medicalCondition) {
        super(RequestType.MEDICAL);
        setCriticalPatients(criticalPatients);
        setPatients(patients);
        setMedicalKitsRequired(medicalKitsRequired);
        this.medicalCondition = medicalCondition;
    }

    public MedicalRequest(int criticalPatients, int medicalKitsRequired, String medicalCondition) {
        this(criticalPatients, 0, medicalKitsRequired, medicalCondition);
    }

    @Override
    public String getRequestTypeLabel() {
        return "MEDICAL";
    }

    public int getCriticalPatients() {
        return criticalPatients;
    }

    public void setCriticalPatients(int criticalPatients) {
        if (criticalPatients < 0) {
            throw new IllegalArgumentException("Critical patients cannot be negative: " + criticalPatients);
        }
        this.criticalPatients = criticalPatients;
        setPeopleAffected(this.criticalPatients + this.patients);
    }

    public int getPatients() {
        return patients;
    }

    public void setPatients(int patients) {
        if (patients < 0) {
            throw new IllegalArgumentException("Patients cannot be negative: " + patients);
        }
        this.patients = patients;
        setPeopleAffected(this.criticalPatients + this.patients);
    }

    public int getMedicalKitsRequired() {
        return medicalKitsRequired;
    }

    public void setMedicalKitsRequired(int medicalKitsRequired) {
        if (medicalKitsRequired < 0) {
            throw new IllegalArgumentException("Medical kits required cannot be negative: " + medicalKitsRequired);
        }
        this.medicalKitsRequired = medicalKitsRequired;
    }

    public String getMedicalCondition() {
        return medicalCondition;
    }

    public void setMedicalCondition(String medicalCondition) {
        this.medicalCondition = medicalCondition;
    }

    @Override
    public String getSpecificDetails() {
        return "Critical Patients: " + criticalPatients +
                ", Patients: " + patients +
                ", Kits Needed: " + medicalKitsRequired +
                (medicalCondition != null && !medicalCondition.isBlank() ? ", Condition: " + medicalCondition : "");
    }

    @Override
    public void setSpecificDetails(String details) {
        this.medicalCondition = details;
    }
}

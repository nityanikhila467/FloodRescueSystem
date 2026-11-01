package com.floodrescue.dto.report;

/**
 * Type-specific details for a Medical emergency request.
 */
public class MedicalNeedDTO {
    private int criticalPatients = 0;
    private int patients = 0;
    private int medicalKitsRequired = 1;
    private String medicalCondition;

    public MedicalNeedDTO() {
    }

    public MedicalNeedDTO(int criticalPatients, int patients, int medicalKitsRequired, String medicalCondition) {
        this.criticalPatients = criticalPatients;
        this.patients = patients;
        this.medicalKitsRequired = medicalKitsRequired;
        this.medicalCondition = medicalCondition;
    }

    public MedicalNeedDTO(int criticalPatients, int medicalKitsRequired, String medicalCondition) {
        this(criticalPatients, 0, medicalKitsRequired, medicalCondition);
    }

    public int getCriticalPatients() {
        return criticalPatients;
    }

    public void setCriticalPatients(int criticalPatients) {
        this.criticalPatients = criticalPatients;
    }

    public int getPatients() {
        return patients;
    }

    public void setPatients(int patients) {
        this.patients = patients;
    }

    public int getMedicalKitsRequired() {
        return medicalKitsRequired;
    }

    public void setMedicalKitsRequired(int medicalKitsRequired) {
        this.medicalKitsRequired = medicalKitsRequired;
    }

    public String getMedicalCondition() {
        return medicalCondition;
    }

    public void setMedicalCondition(String medicalCondition) {
        this.medicalCondition = medicalCondition;
    }
}

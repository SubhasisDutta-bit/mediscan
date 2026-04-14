package com.mediscan.model;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Model representing a doctor-issued prescription containing multiple medicines
 * This is separate from Medication (active medication plan) to maintain historical records
 */
public class Prescription {
    private Long id;
    private Long memberId;
    private Long doctorId;
    private String doctorName;
    private LocalDate prescriptionDate;
    private String clinicHospital;
    private String diagnosis;
    private String notes;
    private byte[] prescriptionImage;
    private String imageMimeType;
    private byte[] prescriptionFile;
    private String fileMimeType;
    private Instant createdAt;
    private Instant updatedAt;
    private String status = "ACTIVE";
    private Long healthIssueId;

    // Constructors
    public Prescription() {
    }

    public Prescription(Long memberId, String doctorName, LocalDate prescriptionDate) {
        this.memberId = memberId;
        this.doctorName = doctorName;
        this.prescriptionDate = prescriptionDate;
    }

    // Getters and setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public String getDoctorName() {
        return doctorName;
    }

    public void setDoctorName(String doctorName) {
        this.doctorName = doctorName;
    }

    public Long getDoctorId() {
        return doctorId;
    }

    public void setDoctorId(Long doctorId) {
        this.doctorId = doctorId;
    }

    public LocalDate getPrescriptionDate() {
        return prescriptionDate;
    }

    public void setPrescriptionDate(LocalDate prescriptionDate) {
        this.prescriptionDate = prescriptionDate;
    }

    public String getClinicHospital() {
        return clinicHospital;
    }

    public void setClinicHospital(String clinicHospital) {
        this.clinicHospital = clinicHospital;
    }

    public String getDiagnosis() {
        return diagnosis;
    }

    public void setDiagnosis(String diagnosis) {
        this.diagnosis = diagnosis;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public byte[] getPrescriptionImage() {
        return prescriptionImage;
    }

    public void setPrescriptionImage(byte[] prescriptionImage) {
        this.prescriptionImage = prescriptionImage;
    }

    public String getImageMimeType() {
        return imageMimeType;
    }

    public void setImageMimeType(String imageMimeType) {
        this.imageMimeType = imageMimeType;
    }

    public byte[] getPrescriptionFile() {
        return prescriptionFile;
    }

    public void setPrescriptionFile(byte[] prescriptionFile) {
        this.prescriptionFile = prescriptionFile;
    }

    public String getFileMimeType() {
        return fileMimeType;
    }

    public void setFileMimeType(String fileMimeType) {
        this.fileMimeType = fileMimeType;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getHealthIssueId() {
        return healthIssueId;
    }

    public void setHealthIssueId(Long healthIssueId) {
        this.healthIssueId = healthIssueId;
    }

    @Override
    public String toString() {
        return String.format("Prescription{id=%d, doctorId=%d, doctor='%s', date='%s', member=%d}", 
            id, doctorId, doctorName, prescriptionDate, memberId);
    }
}


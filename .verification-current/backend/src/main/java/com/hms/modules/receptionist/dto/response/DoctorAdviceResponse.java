package com.hms.modules.receptionist.dto.response;

import java.time.Instant;
import java.util.UUID;

public class DoctorAdviceResponse {

    private UUID id;
    private UUID organizationId;
    private UUID branchId;
    private UUID patientId;
    private UUID doctorId;
    private String adviceType;
    private String clinicalNotes;
    private UUID recommendedWardId;
    private String recommendedAdmissionType;
    private String priority;
    private String status;
    private Instant createdAt;
    private Instant expiresAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }
    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }
    public UUID getDoctorId() { return doctorId; }
    public void setDoctorId(UUID doctorId) { this.doctorId = doctorId; }
    public String getAdviceType() { return adviceType; }
    public void setAdviceType(String adviceType) { this.adviceType = adviceType; }
    public String getClinicalNotes() { return clinicalNotes; }
    public void setClinicalNotes(String clinicalNotes) { this.clinicalNotes = clinicalNotes; }
    public UUID getRecommendedWardId() { return recommendedWardId; }
    public void setRecommendedWardId(UUID recommendedWardId) { this.recommendedWardId = recommendedWardId; }
    public String getRecommendedAdmissionType() { return recommendedAdmissionType; }
    public void setRecommendedAdmissionType(String recommendedAdmissionType) { this.recommendedAdmissionType = recommendedAdmissionType; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
}

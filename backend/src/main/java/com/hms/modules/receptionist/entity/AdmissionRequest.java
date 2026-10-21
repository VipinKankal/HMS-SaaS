package com.hms.modules.receptionist.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "admission_requests")
public class AdmissionRequest {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "doctor_id", nullable = false)
    private UUID doctorId;

    @Column(name = "doctor_advice_id")
    private UUID doctorAdviceId;

    @Column(name = "admission_id")
    private UUID admissionId;

    @Column(name = "admitting_doctor_id")
    private UUID admittingDoctorId;

    @Column(name = "admission_type_id")
    private UUID admissionTypeId;

    @Column(nullable = false)
    private String status = "DRAFT";

    private String priority = "NORMAL";

    @Column(name = "preferred_ward_id")
    private UUID preferredWardId;

    @Column(name = "preferred_bed_id")
    private UUID preferredBedId;

    @Column(name = "attendant_name")
    private String attendantName;

    @Column(name = "attendant_phone")
    private String attendantPhone;

    @Column(name = "attendant_relationship")
    private String attendantRelationship;

    @Column(name = "emergency_contact_name")
    private String emergencyContactName;

    @Column(name = "emergency_contact_phone")
    private String emergencyContactPhone;

    @Column(name = "consent_document_id")
    private UUID consentDocumentId;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "requested_by", nullable = false)
    private UUID requestedBy;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "finalized_by")
    private UUID finalizedBy;

    @Column(name = "finalized_at")
    private Instant finalizedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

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
    public UUID getDoctorAdviceId() { return doctorAdviceId; }
    public void setDoctorAdviceId(UUID doctorAdviceId) { this.doctorAdviceId = doctorAdviceId; }
    public UUID getAdmissionId() { return admissionId; }
    public void setAdmissionId(UUID admissionId) { this.admissionId = admissionId; }
    public UUID getAdmittingDoctorId() { return admittingDoctorId; }
    public void setAdmittingDoctorId(UUID admittingDoctorId) { this.admittingDoctorId = admittingDoctorId; }
    public UUID getAdmissionTypeId() { return admissionTypeId; }
    public void setAdmissionTypeId(UUID admissionTypeId) { this.admissionTypeId = admissionTypeId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public UUID getPreferredWardId() { return preferredWardId; }
    public void setPreferredWardId(UUID preferredWardId) { this.preferredWardId = preferredWardId; }
    public UUID getPreferredBedId() { return preferredBedId; }
    public void setPreferredBedId(UUID preferredBedId) { this.preferredBedId = preferredBedId; }
    public String getAttendantName() { return attendantName; }
    public void setAttendantName(String attendantName) { this.attendantName = attendantName; }
    public String getAttendantPhone() { return attendantPhone; }
    public void setAttendantPhone(String attendantPhone) { this.attendantPhone = attendantPhone; }
    public String getAttendantRelationship() { return attendantRelationship; }
    public void setAttendantRelationship(String attendantRelationship) { this.attendantRelationship = attendantRelationship; }
    public String getEmergencyContactName() { return emergencyContactName; }
    public void setEmergencyContactName(String emergencyContactName) { this.emergencyContactName = emergencyContactName; }
    public String getEmergencyContactPhone() { return emergencyContactPhone; }
    public void setEmergencyContactPhone(String emergencyContactPhone) { this.emergencyContactPhone = emergencyContactPhone; }
    public UUID getConsentDocumentId() { return consentDocumentId; }
    public void setConsentDocumentId(UUID consentDocumentId) { this.consentDocumentId = consentDocumentId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
    public UUID getRequestedBy() { return requestedBy; }
    public void setRequestedBy(UUID requestedBy) { this.requestedBy = requestedBy; }
    public Instant getRequestedAt() { return requestedAt; }
    public void setRequestedAt(Instant requestedAt) { this.requestedAt = requestedAt; }
    public UUID getApprovedBy() { return approvedBy; }
    public void setApprovedBy(UUID approvedBy) { this.approvedBy = approvedBy; }
    public Instant getApprovedAt() { return approvedAt; }
    public void setApprovedAt(Instant approvedAt) { this.approvedAt = approvedAt; }
    public UUID getFinalizedBy() { return finalizedBy; }
    public void setFinalizedBy(UUID finalizedBy) { this.finalizedBy = finalizedBy; }
    public Instant getFinalizedAt() { return finalizedAt; }
    public void setFinalizedAt(Instant finalizedAt) { this.finalizedAt = finalizedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}

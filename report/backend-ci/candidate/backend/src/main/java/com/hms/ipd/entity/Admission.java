package com.hms.modules.ipd.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "admissions")
public class Admission {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "patient_id", nullable = true, columnDefinition = "UUID")
    private UUID patientId;

    @Column(name = "admission_type_id", nullable = true, columnDefinition = "UUID")
    private UUID admissionTypeId;

    @Column(name = "admission_number", nullable = true, columnDefinition = "VARCHAR(100)")
    private String admissionNumber;

    @Column(name = "admitting_doctor_id", nullable = true, columnDefinition = "UUID")
    private UUID admittingDoctorId;

    @Column(name = "admitted_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant admittedAt;

    @Column(name = "discharge_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant dischargeAt;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(30)")
    private String status;

    @Column(name = "reason", nullable = true, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public Admission() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }

    public UUID getAdmissionTypeId() { return admissionTypeId; }
    public void setAdmissionTypeId(UUID admissionTypeId) { this.admissionTypeId = admissionTypeId; }

    public String getAdmissionNumber() { return admissionNumber; }
    public void setAdmissionNumber(String admissionNumber) { this.admissionNumber = admissionNumber; }

    public UUID getAdmittingDoctorId() { return admittingDoctorId; }
    public void setAdmittingDoctorId(UUID admittingDoctorId) { this.admittingDoctorId = admittingDoctorId; }

    public Instant getAdmittedAt() { return admittedAt; }
    public void setAdmittedAt(Instant admittedAt) { this.admittedAt = admittedAt; }

    public Instant getDischargeAt() { return dischargeAt; }
    public void setDischargeAt(Instant dischargeAt) { this.dischargeAt = dischargeAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
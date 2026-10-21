package com.hms.modules.ipd.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "admission_doctors")
public class AdmissionDoctor {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "admission_id", nullable = true, columnDefinition = "UUID")
    private UUID admissionId;

    @Column(name = "doctor_id", nullable = true, columnDefinition = "UUID")
    private UUID doctorId;

    @Column(name = "role_type", nullable = true, columnDefinition = "VARCHAR(100)")
    private String roleType;

    @Column(name = "is_primary", nullable = true, columnDefinition = "BOOLEAN")
    private Boolean isPrimary;

    @Column(name = "assigned_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant assignedAt;

    @Column(name = "removed_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant removedAt;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(30)")
    private String status;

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

    public AdmissionDoctor() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getAdmissionId() { return admissionId; }
    public void setAdmissionId(UUID admissionId) { this.admissionId = admissionId; }

    public UUID getDoctorId() { return doctorId; }
    public void setDoctorId(UUID doctorId) { this.doctorId = doctorId; }

    public String getRoleType() { return roleType; }
    public void setRoleType(String roleType) { this.roleType = roleType; }

    public Boolean getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Boolean isPrimary) { this.isPrimary = isPrimary; }

    public Instant getAssignedAt() { return assignedAt; }
    public void setAssignedAt(Instant assignedAt) { this.assignedAt = assignedAt; }

    public Instant getRemovedAt() { return removedAt; }
    public void setRemovedAt(Instant removedAt) { this.removedAt = removedAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
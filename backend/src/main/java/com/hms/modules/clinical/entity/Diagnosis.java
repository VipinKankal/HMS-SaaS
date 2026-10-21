package com.hms.modules.clinical.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "diagnoses")
public class Diagnosis {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "patient_id", nullable = true, columnDefinition = "UUID")
    private UUID patientId;

    @Column(name = "opd_visit_id", nullable = true, columnDefinition = "UUID")
    private UUID opdVisitId;

    @Column(name = "diagnosis_master_id", nullable = true, columnDefinition = "UUID")
    private UUID diagnosisMasterId;

    @Column(name = "code_snapshot", nullable = true, columnDefinition = "VARCHAR(100)")
    private String codeSnapshot;

    @Column(name = "name_snapshot", nullable = true, columnDefinition = "VARCHAR(250)")
    private String nameSnapshot;

    @Column(name = "diagnosis_type", nullable = true, columnDefinition = "VARCHAR(50)")
    private String diagnosisType;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(30)")
    private String status;

    @Column(name = "diagnosed_by", nullable = true, columnDefinition = "UUID")
    private UUID diagnosedBy;

    @Column(name = "diagnosed_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant diagnosedAt;

    @Column(name = "resolved_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant resolvedAt;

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

    public Diagnosis() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }

    public UUID getOpdVisitId() { return opdVisitId; }
    public void setOpdVisitId(UUID opdVisitId) { this.opdVisitId = opdVisitId; }

    public UUID getDiagnosisMasterId() { return diagnosisMasterId; }
    public void setDiagnosisMasterId(UUID diagnosisMasterId) { this.diagnosisMasterId = diagnosisMasterId; }

    public String getCodeSnapshot() { return codeSnapshot; }
    public void setCodeSnapshot(String codeSnapshot) { this.codeSnapshot = codeSnapshot; }

    public String getNameSnapshot() { return nameSnapshot; }
    public void setNameSnapshot(String nameSnapshot) { this.nameSnapshot = nameSnapshot; }

    public String getDiagnosisType() { return diagnosisType; }
    public void setDiagnosisType(String diagnosisType) { this.diagnosisType = diagnosisType; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public UUID getDiagnosedBy() { return diagnosedBy; }
    public void setDiagnosedBy(UUID diagnosedBy) { this.diagnosedBy = diagnosedBy; }

    public Instant getDiagnosedAt() { return diagnosedAt; }
    public void setDiagnosedAt(Instant diagnosedAt) { this.diagnosedAt = diagnosedAt; }

    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
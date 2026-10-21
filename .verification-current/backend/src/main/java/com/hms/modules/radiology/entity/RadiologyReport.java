package com.hms.modules.radiology.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "radiology_reports")
public class RadiologyReport {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "radiology_study_id", nullable = true, columnDefinition = "UUID")
    private UUID radiologyStudyId;

    @Column(name = "radiologist_id", nullable = true, columnDefinition = "UUID")
    private UUID radiologistId;

    @Column(name = "report_number", nullable = true, columnDefinition = "VARCHAR(100)")
    private String reportNumber;

    @Column(name = "findings", nullable = true, columnDefinition = "TEXT")
    private String findings;

    @Column(name = "impression", nullable = true, columnDefinition = "TEXT")
    private String impression;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
    private String status;

    @Column(name = "preliminary_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant preliminaryAt;

    @Column(name = "finalized_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant finalizedAt;

    @Column(name = "amended_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant amendedAt;

    @Column(name = "document_id", nullable = true, columnDefinition = "UUID")
    private UUID documentId;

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

    public RadiologyReport() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getRadiologyStudyId() { return radiologyStudyId; }
    public void setRadiologyStudyId(UUID radiologyStudyId) { this.radiologyStudyId = radiologyStudyId; }

    public UUID getRadiologistId() { return radiologistId; }
    public void setRadiologistId(UUID radiologistId) { this.radiologistId = radiologistId; }

    public String getReportNumber() { return reportNumber; }
    public void setReportNumber(String reportNumber) { this.reportNumber = reportNumber; }

    public String getFindings() { return findings; }
    public void setFindings(String findings) { this.findings = findings; }

    public String getImpression() { return impression; }
    public void setImpression(String impression) { this.impression = impression; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getPreliminaryAt() { return preliminaryAt; }
    public void setPreliminaryAt(Instant preliminaryAt) { this.preliminaryAt = preliminaryAt; }

    public Instant getFinalizedAt() { return finalizedAt; }
    public void setFinalizedAt(Instant finalizedAt) { this.finalizedAt = finalizedAt; }

    public Instant getAmendedAt() { return amendedAt; }
    public void setAmendedAt(Instant amendedAt) { this.amendedAt = amendedAt; }

    public UUID getDocumentId() { return documentId; }
    public void setDocumentId(UUID documentId) { this.documentId = documentId; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
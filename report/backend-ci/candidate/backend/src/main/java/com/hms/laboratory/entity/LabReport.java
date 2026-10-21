package com.hms.modules.laboratory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "lab_reports")
public class LabReport {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "lab_order_id", nullable = true, columnDefinition = "UUID")
    private UUID labOrderId;

    @Column(name = "report_number", nullable = true, columnDefinition = "VARCHAR(100)")
    private String reportNumber;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
    private String status;

    @Column(name = "generated_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant generatedAt;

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

    public LabReport() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getLabOrderId() { return labOrderId; }
    public void setLabOrderId(UUID labOrderId) { this.labOrderId = labOrderId; }

    public String getReportNumber() { return reportNumber; }
    public void setReportNumber(String reportNumber) { this.reportNumber = reportNumber; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }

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
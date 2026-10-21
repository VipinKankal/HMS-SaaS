package com.hms.modules.laboratory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "lab_results")
public class LabResult {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "lab_order_item_id", nullable = true, columnDefinition = "UUID")
    private UUID labOrderItemId;

    @Column(name = "entered_by", nullable = true, columnDefinition = "UUID")
    private UUID enteredBy;

    @Column(name = "verified_by", nullable = true, columnDefinition = "UUID")
    private UUID verifiedBy;

    @Column(name = "finalized_by", nullable = true, columnDefinition = "UUID")
    private UUID finalizedBy;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
    private String status;

    @Column(name = "result_summary", nullable = true, columnDefinition = "TEXT")
    private String resultSummary;

    @Column(name = "entered_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant enteredAt;

    @Column(name = "verified_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant verifiedAt;

    @Column(name = "finalized_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant finalizedAt;

    @Column(name = "amended_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant amendedAt;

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

    public LabResult() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getLabOrderItemId() { return labOrderItemId; }
    public void setLabOrderItemId(UUID labOrderItemId) { this.labOrderItemId = labOrderItemId; }

    public UUID getEnteredBy() { return enteredBy; }
    public void setEnteredBy(UUID enteredBy) { this.enteredBy = enteredBy; }

    public UUID getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(UUID verifiedBy) { this.verifiedBy = verifiedBy; }

    public UUID getFinalizedBy() { return finalizedBy; }
    public void setFinalizedBy(UUID finalizedBy) { this.finalizedBy = finalizedBy; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getResultSummary() { return resultSummary; }
    public void setResultSummary(String resultSummary) { this.resultSummary = resultSummary; }

    public Instant getEnteredAt() { return enteredAt; }
    public void setEnteredAt(Instant enteredAt) { this.enteredAt = enteredAt; }

    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }

    public Instant getFinalizedAt() { return finalizedAt; }
    public void setFinalizedAt(Instant finalizedAt) { this.finalizedAt = finalizedAt; }

    public Instant getAmendedAt() { return amendedAt; }
    public void setAmendedAt(Instant amendedAt) { this.amendedAt = amendedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
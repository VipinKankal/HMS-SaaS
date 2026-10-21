package com.hms.modules.laboratory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "lab_samples")
public class LabSample {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "lab_order_id", nullable = true, columnDefinition = "UUID")
    private UUID labOrderId;

    @Column(name = "sample_type_id", nullable = true, columnDefinition = "UUID")
    private UUID sampleTypeId;

    @Column(name = "barcode", nullable = true, columnDefinition = "VARCHAR(150)")
    private String barcode;

    @Column(name = "collected_by", nullable = true, columnDefinition = "UUID")
    private UUID collectedBy;

    @Column(name = "collected_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant collectedAt;

    @Column(name = "received_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant receivedAt;

    @Column(name = "rejected_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant rejectedAt;

    @Column(name = "rejection_reason", nullable = true, columnDefinition = "VARCHAR(500)")
    private String rejectionReason;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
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

    public LabSample() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getLabOrderId() { return labOrderId; }
    public void setLabOrderId(UUID labOrderId) { this.labOrderId = labOrderId; }

    public UUID getSampleTypeId() { return sampleTypeId; }
    public void setSampleTypeId(UUID sampleTypeId) { this.sampleTypeId = sampleTypeId; }

    public String getBarcode() { return barcode; }
    public void setBarcode(String barcode) { this.barcode = barcode; }

    public UUID getCollectedBy() { return collectedBy; }
    public void setCollectedBy(UUID collectedBy) { this.collectedBy = collectedBy; }

    public Instant getCollectedAt() { return collectedAt; }
    public void setCollectedAt(Instant collectedAt) { this.collectedAt = collectedAt; }

    public Instant getReceivedAt() { return receivedAt; }
    public void setReceivedAt(Instant receivedAt) { this.receivedAt = receivedAt; }

    public Instant getRejectedAt() { return rejectedAt; }
    public void setRejectedAt(Instant rejectedAt) { this.rejectedAt = rejectedAt; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
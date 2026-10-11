package com.hms.radiology;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "radiology_studies")
public class RadiologyStudy {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "radiology_order_id", nullable = true, columnDefinition = "UUID")
    private UUID radiologyOrderId;

    @Column(name = "modality_id", nullable = true, columnDefinition = "UUID")
    private UUID modalityId;

    @Column(name = "performed_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant performedAt;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
    private String status;

    @Column(name = "technician_user_id", nullable = true, columnDefinition = "UUID")
    private UUID technicianUserId;

    @Column(name = "completed_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant completedAt;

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

    protected RadiologyStudy() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getRadiologyOrderId() { return radiologyOrderId; }
    public void setRadiologyOrderId(UUID radiologyOrderId) { this.radiologyOrderId = radiologyOrderId; }

    public UUID getModalityId() { return modalityId; }
    public void setModalityId(UUID modalityId) { this.modalityId = modalityId; }

    public Instant getPerformedAt() { return performedAt; }
    public void setPerformedAt(Instant performedAt) { this.performedAt = performedAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public UUID getTechnicianUserId() { return technicianUserId; }
    public void setTechnicianUserId(UUID technicianUserId) { this.technicianUserId = technicianUserId; }

    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
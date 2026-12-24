package com.hms.modules.clinical.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "consultation_investigations")
public class ConsultationInvestigation {

    @Id
    @Column(nullable = false, columnDefinition = "UUID")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "consultation_id", nullable = false)
    private Consultation consultation;

    @Column(name = "organization_id", nullable = false, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = false, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "modality", nullable = false, length = 20)
    private String modality;

    @Column(name = "source", nullable = false, length = 20)
    private String source;

    @Column(name = "catalog_item_id", columnDefinition = "UUID")
    private UUID catalogItemId;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "catalog_requested", nullable = false)
    private boolean catalogRequested;

    @Column(name = "catalog_request_status", nullable = false, length = 20)
    private String catalogRequestStatus;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @PrePersist
    protected void assignIdAndCreatedAt() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public Consultation getConsultation() { return consultation; }
    public void setConsultation(Consultation consultation) { this.consultation = consultation; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getModality() { return modality; }
    public void setModality(String modality) { this.modality = modality; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public UUID getCatalogItemId() { return catalogItemId; }
    public void setCatalogItemId(UUID catalogItemId) { this.catalogItemId = catalogItemId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public boolean isCatalogRequested() { return catalogRequested; }
    public void setCatalogRequested(boolean catalogRequested) { this.catalogRequested = catalogRequested; }
    public String getCatalogRequestStatus() { return catalogRequestStatus; }
    public void setCatalogRequestStatus(String catalogRequestStatus) { this.catalogRequestStatus = catalogRequestStatus; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

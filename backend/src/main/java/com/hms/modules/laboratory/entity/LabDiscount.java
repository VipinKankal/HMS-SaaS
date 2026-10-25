package com.hms.modules.laboratory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "lab_discounts")
public class LabDiscount {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "name", nullable = true, columnDefinition = "VARCHAR(200)")
    private String name;

    @Column(name = "kind", nullable = true, columnDefinition = "VARCHAR(20)")
    private String kind;

    @Column(name = "value", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal value;

    @Column(name = "eligible_type", nullable = true, columnDefinition = "VARCHAR(20)")
    private String eligibleType;

    @Column(name = "eligible_id", nullable = true, columnDefinition = "UUID")
    private UUID eligibleId;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "effective_from", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant effectiveFrom;

    @Column(name = "effective_until", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant effectiveUntil;

    @Column(name = "reason", nullable = true, columnDefinition = "VARCHAR(500)")
    private String reason;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(20)")
    private String status;

    @Column(name = "created_by", nullable = true, columnDefinition = "UUID")
    private UUID createdBy;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (createdAt == null) createdAt = Instant.now();
        if (status == null || status.isBlank()) status = "DRAFT";
    }

    public LabDiscount() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }

    public BigDecimal getValue() { return value; }
    public void setValue(BigDecimal value) { this.value = value; }

    public String getEligibleType() { return eligibleType; }
    public void setEligibleType(String eligibleType) { this.eligibleType = eligibleType; }

    public UUID getEligibleId() { return eligibleId; }
    public void setEligibleId(UUID eligibleId) { this.eligibleId = eligibleId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public Instant getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(Instant effectiveFrom) { this.effectiveFrom = effectiveFrom; }

    public Instant getEffectiveUntil() { return effectiveUntil; }
    public void setEffectiveUntil(Instant effectiveUntil) { this.effectiveUntil = effectiveUntil; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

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
@Table(name = "lab_package_prices")
public class LabPackagePrice {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "package_id", nullable = true, columnDefinition = "UUID")
    private UUID packageId;

    @Column(name = "composition_version_id", nullable = true, columnDefinition = "UUID")
    private UUID compositionVersionId;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "package_price", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal packagePrice;

    @Column(name = "mrp", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal mrp;

    @Column(name = "hospital_selling_price", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal hospitalSellingPrice;

    @Column(name = "effective_from", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant effectiveFrom;

    @Column(name = "reason", nullable = true, columnDefinition = "VARCHAR(500)")
    private String reason;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(20)")
    private String status;

    @Column(name = "version_number", nullable = true, columnDefinition = "INTEGER")
    private Integer versionNumber;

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
        if (status == null || status.isBlank()) status = "PUBLISHED";
        if (versionNumber == null) versionNumber = 1;
    }

    public LabPackagePrice() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getPackageId() { return packageId; }
    public void setPackageId(UUID packageId) { this.packageId = packageId; }

    public UUID getCompositionVersionId() { return compositionVersionId; }
    public void setCompositionVersionId(UUID compositionVersionId) { this.compositionVersionId = compositionVersionId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public BigDecimal getPackagePrice() { return packagePrice; }
    public void setPackagePrice(BigDecimal packagePrice) { this.packagePrice = packagePrice; }

    public BigDecimal getMrp() { return mrp; }
    public void setMrp(BigDecimal mrp) { this.mrp = mrp; }

    public BigDecimal getHospitalSellingPrice() { return hospitalSellingPrice; }
    public void setHospitalSellingPrice(BigDecimal hospitalSellingPrice) { this.hospitalSellingPrice = hospitalSellingPrice; }

    public Instant getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(Instant effectiveFrom) { this.effectiveFrom = effectiveFrom; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getVersionNumber() { return versionNumber; }
    public void setVersionNumber(Integer versionNumber) { this.versionNumber = versionNumber; }

    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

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
@Table(name = "lab_tax_rules")
public class LabTaxRule {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "rule_name", nullable = true, columnDefinition = "VARCHAR(200)")
    private String ruleName;

    @Column(name = "service_category", nullable = true, columnDefinition = "VARCHAR(200)")
    private String serviceCategory;

    @Column(name = "applicable_rate", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal applicableRate;

    @Column(name = "effective_from", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant effectiveFrom;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "exemption_classification", nullable = true, columnDefinition = "VARCHAR(100)")
    private String exemptionClassification;

    @Column(name = "version", nullable = true, columnDefinition = "INTEGER")
    private Integer version;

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
        if (version == null) version = 1;
        if (status == null || status.isBlank()) status = "DRAFT";
    }

    public LabTaxRule() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }

    public String getServiceCategory() { return serviceCategory; }
    public void setServiceCategory(String serviceCategory) { this.serviceCategory = serviceCategory; }

    public BigDecimal getApplicableRate() { return applicableRate; }
    public void setApplicableRate(BigDecimal applicableRate) { this.applicableRate = applicableRate; }

    public Instant getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(Instant effectiveFrom) { this.effectiveFrom = effectiveFrom; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public String getExemptionClassification() { return exemptionClassification; }
    public void setExemptionClassification(String exemptionClassification) { this.exemptionClassification = exemptionClassification; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

package com.hms.modules.saasbilling.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;
import java.math.BigDecimal;

@Entity
@Table(name = "saas_coupons")
public class SaasCoupon {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "company_id", nullable = true, columnDefinition = "UUID")
    private UUID companyId;

    @Column(name = "code", nullable = true, columnDefinition = "VARCHAR(100)")
    private String code;

    @Column(name = "name", nullable = true, columnDefinition = "VARCHAR(150)")
    private String name;

    @Column(name = "discount_type", nullable = true, columnDefinition = "VARCHAR(50)")
    private String discountType;

    @Column(name = "discount_value", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal discountValue;

    @Column(name = "max_discount_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal maxDiscountAmount;

    @Column(name = "max_total_usages", nullable = true, columnDefinition = "INTEGER")
    private Integer maxTotalUsages;

    @Column(name = "max_usages_per_organization", nullable = true, columnDefinition = "INTEGER")
    private Integer maxUsagesPerOrganization;

    @Column(name = "valid_from", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant validFrom;

    @Column(name = "valid_to", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant validTo;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(30)")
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

    public SaasCoupon() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getCompanyId() { return companyId; }
    public void setCompanyId(UUID companyId) { this.companyId = companyId; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDiscountType() { return discountType; }
    public void setDiscountType(String discountType) { this.discountType = discountType; }

    public BigDecimal getDiscountValue() { return discountValue; }
    public void setDiscountValue(BigDecimal discountValue) { this.discountValue = discountValue; }

    public BigDecimal getMaxDiscountAmount() { return maxDiscountAmount; }
    public void setMaxDiscountAmount(BigDecimal maxDiscountAmount) { this.maxDiscountAmount = maxDiscountAmount; }

    public Integer getMaxTotalUsages() { return maxTotalUsages; }
    public void setMaxTotalUsages(Integer maxTotalUsages) { this.maxTotalUsages = maxTotalUsages; }

    public Integer getMaxUsagesPerOrganization() { return maxUsagesPerOrganization; }
    public void setMaxUsagesPerOrganization(Integer maxUsagesPerOrganization) { this.maxUsagesPerOrganization = maxUsagesPerOrganization; }

    public Instant getValidFrom() { return validFrom; }
    public void setValidFrom(Instant validFrom) { this.validFrom = validFrom; }

    public Instant getValidTo() { return validTo; }
    public void setValidTo(Instant validTo) { this.validTo = validTo; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
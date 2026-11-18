package com.hms.modules.master.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "service_masters")
public class ServiceMaster {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "department_id", nullable = true, columnDefinition = "UUID")
    private UUID departmentId;

    @Column(name = "code", nullable = true, columnDefinition = "VARCHAR(100)")
    private String code;

    @Column(name = "name", nullable = true, columnDefinition = "VARCHAR(250)")
    private String name;

    @Column(name = "description", nullable = true, columnDefinition = "TEXT")
    private String description;

    @Column(name = "service_type", nullable = true, columnDefinition = "VARCHAR(100)")
    private String serviceType;

    @Column(name = "service_category", columnDefinition = "VARCHAR(30)")
    private String serviceCategory;

    @Column(name = "default_price", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal defaultPrice;

    @Column(name = "tax_applicable", nullable = true, columnDefinition = "BOOLEAN")
    private Boolean taxApplicable;

    @Column(name = "tax_code", nullable = true, columnDefinition = "VARCHAR(50)")
    private String taxCode;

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

    public ServiceMaster() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getDepartmentId() { return departmentId; }
    public void setDepartmentId(UUID departmentId) { this.departmentId = departmentId; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getServiceType() { return serviceType; }
    public void setServiceType(String serviceType) { this.serviceType = serviceType; }
    public String getServiceCategory() { return serviceCategory; }
    public void setServiceCategory(String serviceCategory) { this.serviceCategory = serviceCategory; }

    public BigDecimal getDefaultPrice() { return defaultPrice; }
    public void setDefaultPrice(BigDecimal defaultPrice) { this.defaultPrice = defaultPrice; }

    public Boolean getTaxApplicable() { return taxApplicable; }
    public void setTaxApplicable(Boolean taxApplicable) { this.taxApplicable = taxApplicable; }

    public String getTaxCode() { return taxCode; }
    public void setTaxCode(String taxCode) { this.taxCode = taxCode; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}

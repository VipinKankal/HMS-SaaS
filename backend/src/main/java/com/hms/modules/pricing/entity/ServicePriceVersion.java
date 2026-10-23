package com.hms.modules.pricing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * An immutable, effective-dated price version for an owner-managed service
 * (doctor consultation fee, laboratory test price, radiology procedure price).
 *
 * <p>The money columns (previousPrice/price) are written once at insert and never
 * mutated afterwards; a price change inserts a new row. Status and effectiveTo are
 * lifecycle transitions only.</p>
 */
@Entity
@Table(name = "service_price_versions")
public class ServicePriceVersion {

    public static final String STATUS_SCHEDULED = "SCHEDULED";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_SUPERSEDED = "SUPERSEDED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String KIND_DOCTOR_FEE = "DOCTOR_FEE";
    public static final String KIND_LAB_TEST = "LAB_TEST";
    public static final String KIND_RADIOLOGY_PROCEDURE = "RADIOLOGY_PROCEDURE";

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "service_kind", nullable = false, columnDefinition = "VARCHAR(30)")
    private String serviceKind;

    @Column(name = "service_id", nullable = false, columnDefinition = "UUID")
    private UUID serviceId;

    @Column(name = "appointment_type_id", nullable = true, columnDefinition = "UUID")
    private UUID appointmentTypeId;

    @Column(name = "previous_price", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal previousPrice;

    @Column(name = "price", nullable = false, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal price;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency_code", nullable = true, columnDefinition = "CHAR(3)")
    private String currencyCode;

    @Column(name = "effective_from", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant effectiveFrom;

    @Column(name = "effective_to", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant effectiveTo;

    @Column(name = "status", nullable = false, columnDefinition = "VARCHAR(30)")
    private String status;

    @Column(name = "change_reason", nullable = true, columnDefinition = "VARCHAR(500)")
    private String changeReason;

    @Column(name = "created_by", nullable = false, columnDefinition = "UUID")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public ServicePriceVersion() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public String getServiceKind() { return serviceKind; }
    public void setServiceKind(String serviceKind) { this.serviceKind = serviceKind; }

    public UUID getServiceId() { return serviceId; }
    public void setServiceId(UUID serviceId) { this.serviceId = serviceId; }

    public UUID getAppointmentTypeId() { return appointmentTypeId; }
    public void setAppointmentTypeId(UUID appointmentTypeId) { this.appointmentTypeId = appointmentTypeId; }

    public BigDecimal getPreviousPrice() { return previousPrice; }
    public void setPreviousPrice(BigDecimal previousPrice) { this.previousPrice = previousPrice; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public Instant getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(Instant effectiveFrom) { this.effectiveFrom = effectiveFrom; }

    public Instant getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(Instant effectiveTo) { this.effectiveTo = effectiveTo; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}

package com.hms.modules.patientbilling.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;
import java.math.BigDecimal;

@Entity
@Table(name = "patient_charges")
public class PatientCharge {

    @Column(name = "radiology_order_id")
    private UUID radiologyOrderId;
    @Column(name = "radiology_pricing_version_id")
    private UUID radiologyPricingVersionId;
    @Column(name = "radiology_currency_code")
    private String radiologyCurrencyCode;
    @Column(name = "radiology_procedure_name")
    private String radiologyProcedureName;
    public UUID getRadiologyOrderId() { return radiologyOrderId; }
    public void setRadiologyOrderId(UUID radiologyOrderId) { this.radiologyOrderId = radiologyOrderId; }
    public UUID getRadiologyPricingVersionId() { return radiologyPricingVersionId; }
    public String getRadiologyCurrencyCode() { return radiologyCurrencyCode; }
    public String getRadiologyProcedureName() { return radiologyProcedureName; }

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "patient_id", nullable = true, columnDefinition = "UUID")
    private UUID patientId;

    @Column(name = "service_id", nullable = true, columnDefinition = "UUID")
    private UUID serviceId;

    @Column(name = "opd_visit_id", nullable = true, columnDefinition = "UUID")
    private UUID opdVisitId;

    @Column(name = "admission_id", nullable = true, columnDefinition = "UUID")
    private UUID admissionId;

    @Column(name = "quantity", nullable = true, columnDefinition = "NUMERIC(12,3)")
    private BigDecimal quantity;

    @Column(name = "unit_price", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal unitPrice;

    @Column(name = "gross_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal grossAmount;

    @Column(name = "charge_date", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant chargeDate;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(30)")
    private String status;

    @Column(name = "created_by", nullable = true, columnDefinition = "UUID")
    private UUID createdBy;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @Column(name = "laboratory_order_item_id", nullable = true, columnDefinition = "UUID")
    private UUID laboratoryOrderItemId;

    @Column(name = "laboratory_pricing_version_id", nullable = true, columnDefinition = "UUID")
    private UUID laboratoryPricingVersionId;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public PatientCharge() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }

    public UUID getServiceId() { return serviceId; }
    public void setServiceId(UUID serviceId) { this.serviceId = serviceId; }

    public UUID getOpdVisitId() { return opdVisitId; }
    public void setOpdVisitId(UUID opdVisitId) { this.opdVisitId = opdVisitId; }

    public UUID getAdmissionId() { return admissionId; }
    public void setAdmissionId(UUID admissionId) { this.admissionId = admissionId; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public BigDecimal getGrossAmount() { return grossAmount; }
    public void setGrossAmount(BigDecimal grossAmount) { this.grossAmount = grossAmount; }

    public Instant getChargeDate() { return chargeDate; }
    public void setChargeDate(Instant chargeDate) { this.chargeDate = chargeDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public UUID getLaboratoryOrderItemId() { return laboratoryOrderItemId; }
    public void setLaboratoryOrderItemId(UUID laboratoryOrderItemId) { this.laboratoryOrderItemId = laboratoryOrderItemId; }

    public UUID getLaboratoryPricingVersionId() { return laboratoryPricingVersionId; }
    public void setLaboratoryPricingVersionId(UUID laboratoryPricingVersionId) { this.laboratoryPricingVersionId = laboratoryPricingVersionId; }

}

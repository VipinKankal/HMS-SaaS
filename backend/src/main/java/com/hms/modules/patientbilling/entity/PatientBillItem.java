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
@Table(name = "patient_bill_items")
public class PatientBillItem {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "patient_bill_id", nullable = true, columnDefinition = "UUID")
    private UUID patientBillId;

    @Column(name = "patient_charge_id", nullable = true, columnDefinition = "UUID")
    private UUID patientChargeId;

    @Column(name = "service_name_snapshot", nullable = true, columnDefinition = "VARCHAR(250)")
    private String serviceNameSnapshot;

    @Column(name = "quantity", nullable = true, columnDefinition = "NUMERIC(12,3)")
    private BigDecimal quantity;

    @Column(name = "unit_price", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal unitPrice;

    @Column(name = "gross_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal grossAmount;

    @Column(name = "discount_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal discountAmount;

    @Column(name = "taxable_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal taxableAmount;

    @Column(name = "tax_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal taxAmount;

    @Column(name = "total_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal totalAmount;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @Column(name = "laboratory_order_item_id", nullable = true, columnDefinition = "UUID")
    private UUID laboratoryOrderItemId;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public PatientBillItem() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getPatientBillId() { return patientBillId; }
    public void setPatientBillId(UUID patientBillId) { this.patientBillId = patientBillId; }

    public UUID getPatientChargeId() { return patientChargeId; }
    public void setPatientChargeId(UUID patientChargeId) { this.patientChargeId = patientChargeId; }

    public String getServiceNameSnapshot() { return serviceNameSnapshot; }
    public void setServiceNameSnapshot(String serviceNameSnapshot) { this.serviceNameSnapshot = serviceNameSnapshot; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public BigDecimal getGrossAmount() { return grossAmount; }
    public void setGrossAmount(BigDecimal grossAmount) { this.grossAmount = grossAmount; }

    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }

    public BigDecimal getTaxableAmount() { return taxableAmount; }
    public void setTaxableAmount(BigDecimal taxableAmount) { this.taxableAmount = taxableAmount; }

    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public UUID getLaboratoryOrderItemId() { return laboratoryOrderItemId; }
    public void setLaboratoryOrderItemId(UUID laboratoryOrderItemId) { this.laboratoryOrderItemId = laboratoryOrderItemId; }

}
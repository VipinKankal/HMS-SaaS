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
@Table(name = "patient_bills")
public class PatientBill {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "patient_id", nullable = true, columnDefinition = "UUID")
    private UUID patientId;

    @Column(name = "appointment_id", columnDefinition = "UUID")
    private UUID appointmentId;

    @Column(name = "bill_number", nullable = true, columnDefinition = "VARCHAR(100)")
    private String billNumber;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
    private String status;

    @Column(name = "gross_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal grossAmount;

    @Column(name = "discount_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal discountAmount;

    @Column(name = "taxable_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal taxableAmount;

    @Column(name = "tax_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal taxAmount;

    @Column(name = "round_off", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal roundOff;

    @Column(name = "grand_total", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal grandTotal;

    @Column(name = "paid_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal paidAmount;

    @Column(name = "outstanding_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal outstandingAmount;

    @Column(name = "issued_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant issuedAt;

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

    public PatientBill() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }

    public UUID getAppointmentId() { return appointmentId; }
    public void setAppointmentId(UUID appointmentId) { this.appointmentId = appointmentId; }

    public String getBillNumber() { return billNumber; }
    public void setBillNumber(String billNumber) { this.billNumber = billNumber; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public BigDecimal getGrossAmount() { return grossAmount; }
    public void setGrossAmount(BigDecimal grossAmount) { this.grossAmount = grossAmount; }

    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }

    public BigDecimal getTaxableAmount() { return taxableAmount; }
    public void setTaxableAmount(BigDecimal taxableAmount) { this.taxableAmount = taxableAmount; }

    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }

    public BigDecimal getRoundOff() { return roundOff; }
    public void setRoundOff(BigDecimal roundOff) { this.roundOff = roundOff; }

    public BigDecimal getGrandTotal() { return grandTotal; }
    public void setGrandTotal(BigDecimal grandTotal) { this.grandTotal = grandTotal; }

    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }

    public BigDecimal getOutstandingAmount() { return outstandingAmount; }
    public void setOutstandingAmount(BigDecimal outstandingAmount) { this.outstandingAmount = outstandingAmount; }

    public Instant getIssuedAt() { return issuedAt; }
    public void setIssuedAt(Instant issuedAt) { this.issuedAt = issuedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
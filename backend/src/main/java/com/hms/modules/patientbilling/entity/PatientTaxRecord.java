package com.hms.modules.patientbilling.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import java.math.BigDecimal;

@Entity
@Table(name = "patient_tax_records")
public class PatientTaxRecord {
    @Column(name="ipd_tax_version_id") private UUID ipdTaxVersionId;
    public UUID getIpdTaxVersionId() {return ipdTaxVersionId;}
    public void setIpdTaxVersionId(UUID value) {ipdTaxVersionId=value;}

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "patient_bill_id", nullable = true, columnDefinition = "UUID")
    private UUID patientBillId;

    @Column(name = "patient_bill_item_id", nullable = true, columnDefinition = "UUID")
    private UUID patientBillItemId;

    @Column(name = "tax_name", nullable = true, columnDefinition = "VARCHAR(100)")
    private String taxName;

    @Column(name = "tax_code", nullable = true, columnDefinition = "VARCHAR(50)")
    private String taxCode;

    @Column(name = "rate", nullable = true, columnDefinition = "NUMERIC(8,4)")
    private BigDecimal rate;

    @Column(name = "taxable_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal taxableAmount;

    @Column(name = "tax_amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal taxAmount;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public PatientTaxRecord() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getPatientBillId() { return patientBillId; }
    public void setPatientBillId(UUID patientBillId) { this.patientBillId = patientBillId; }

    public UUID getPatientBillItemId() { return patientBillItemId; }
    public void setPatientBillItemId(UUID patientBillItemId) { this.patientBillItemId = patientBillItemId; }

    public String getTaxName() { return taxName; }
    public void setTaxName(String taxName) { this.taxName = taxName; }

    public String getTaxCode() { return taxCode; }
    public void setTaxCode(String taxCode) { this.taxCode = taxCode; }

    public BigDecimal getRate() { return rate; }
    public void setRate(BigDecimal rate) { this.rate = rate; }

    public BigDecimal getTaxableAmount() { return taxableAmount; }
    public void setTaxableAmount(BigDecimal taxableAmount) { this.taxableAmount = taxableAmount; }

    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

}

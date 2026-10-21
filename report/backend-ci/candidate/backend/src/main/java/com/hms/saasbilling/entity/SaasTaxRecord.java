package com.hms.modules.saasbilling.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import java.math.BigDecimal;

@Entity
@Table(name = "saas_tax_records")
public class SaasTaxRecord {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "saas_invoice_id", nullable = true, columnDefinition = "UUID")
    private UUID saasInvoiceId;

    @Column(name = "saas_invoice_item_id", nullable = true, columnDefinition = "UUID")
    private UUID saasInvoiceItemId;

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

    public SaasTaxRecord() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getSaasInvoiceId() { return saasInvoiceId; }
    public void setSaasInvoiceId(UUID saasInvoiceId) { this.saasInvoiceId = saasInvoiceId; }

    public UUID getSaasInvoiceItemId() { return saasInvoiceItemId; }
    public void setSaasInvoiceItemId(UUID saasInvoiceItemId) { this.saasInvoiceItemId = saasInvoiceItemId; }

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
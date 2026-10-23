package com.hms.modules.saasbilling.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.math.BigDecimal;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "saas_payments")
public class SaasPayment {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "saas_invoice_id", nullable = true, columnDefinition = "UUID")
    private UUID saasInvoiceId;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal amount;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency_code", nullable = true, columnDefinition = "CHAR(3)")
    private String currencyCode;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
    private String status;

    @Column(name = "paid_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant paidAt;

    @Column(name = "reference_number", nullable = true, columnDefinition = "VARCHAR(255)")
    private String referenceNumber;

    @Column(name = "receipt_reference", length = 500) private String receiptReference;
    @Column(name = "submitted_at", columnDefinition = "TIMESTAMPTZ") private Instant submittedAt;
    @Column(name = "verified_at", columnDefinition = "TIMESTAMPTZ") private Instant verifiedAt;
    @Column(name = "verified_by", columnDefinition = "UUID") private UUID verifiedBy;
    @Column(name = "verification_notes", length = 2000) private String verificationNotes;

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

    public SaasPayment() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getSaasInvoiceId() { return saasInvoiceId; }
    public void setSaasInvoiceId(UUID saasInvoiceId) { this.saasInvoiceId = saasInvoiceId; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getPaidAt() { return paidAt; }
    public void setPaidAt(Instant paidAt) { this.paidAt = paidAt; }

    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    public String getReceiptReference() { return receiptReference; }
    public void setReceiptReference(String value) { receiptReference = value; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant value) { submittedAt = value; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant value) { verifiedAt = value; }
    public UUID getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(UUID value) { verifiedBy = value; }
    public String getVerificationNotes() { return verificationNotes; }
    public void setVerificationNotes(String value) { verificationNotes = value; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}

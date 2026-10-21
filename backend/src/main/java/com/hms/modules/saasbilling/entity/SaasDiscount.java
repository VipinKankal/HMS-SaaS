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
@Table(name = "saas_discounts")
public class SaasDiscount {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "saas_invoice_id", nullable = true, columnDefinition = "UUID")
    private UUID saasInvoiceId;

    @Column(name = "discount_type", nullable = true, columnDefinition = "VARCHAR(50)")
    private String discountType;

    @Column(name = "description", nullable = true, columnDefinition = "VARCHAR(500)")
    private String description;

    @Column(name = "percentage", nullable = true, columnDefinition = "NUMERIC(8,4)")
    private BigDecimal percentage;

    @Column(name = "amount", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal amount;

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

    public SaasDiscount() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getSaasInvoiceId() { return saasInvoiceId; }
    public void setSaasInvoiceId(UUID saasInvoiceId) { this.saasInvoiceId = saasInvoiceId; }

    public String getDiscountType() { return discountType; }
    public void setDiscountType(String discountType) { this.discountType = discountType; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getPercentage() { return percentage; }
    public void setPercentage(BigDecimal percentage) { this.percentage = percentage; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
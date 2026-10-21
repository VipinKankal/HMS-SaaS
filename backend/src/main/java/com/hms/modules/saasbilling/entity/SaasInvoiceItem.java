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
@Table(name = "saas_invoice_items")
public class SaasInvoiceItem {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "saas_invoice_id", nullable = true, columnDefinition = "UUID")
    private UUID saasInvoiceId;

    @Column(name = "plan_id", nullable = true, columnDefinition = "UUID")
    private UUID planId;

    @Column(name = "description", nullable = true, columnDefinition = "VARCHAR(500)")
    private String description;

    @Column(name = "quantity", nullable = true, columnDefinition = "NUMERIC(12,3)")
    private BigDecimal quantity;

    @Column(name = "unit_price", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal unitPrice;

    @Column(name = "price_snapshot", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal priceSnapshot;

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

    public SaasInvoiceItem() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getSaasInvoiceId() { return saasInvoiceId; }
    public void setSaasInvoiceId(UUID saasInvoiceId) { this.saasInvoiceId = saasInvoiceId; }

    public UUID getPlanId() { return planId; }
    public void setPlanId(UUID planId) { this.planId = planId; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

    public BigDecimal getPriceSnapshot() { return priceSnapshot; }
    public void setPriceSnapshot(BigDecimal priceSnapshot) { this.priceSnapshot = priceSnapshot; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
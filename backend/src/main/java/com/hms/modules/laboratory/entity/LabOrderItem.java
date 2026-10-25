package com.hms.modules.laboratory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "lab_order_items")
public class LabOrderItem {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "lab_order_id", nullable = true, columnDefinition = "UUID")
    private UUID labOrderId;

    @Column(name = "lab_test_master_id", nullable = true, columnDefinition = "UUID")
    private UUID labTestMasterId;

    @Column(name = "test_code_snapshot", nullable = true, columnDefinition = "VARCHAR(100)")
    private String testCodeSnapshot;

    @Column(name = "test_name_snapshot", nullable = true, columnDefinition = "VARCHAR(200)")
    private String testNameSnapshot;

    @Column(name = "price_snapshot", nullable = true, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal priceSnapshot;

    @Column(name = "pricing_version_id")
    private UUID pricingVersionId;
    public UUID getPricingVersionId() { return pricingVersionId; }
    public void setPricingVersionId(UUID value) { pricingVersionId=value; }

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
    private String status;

    @Column(name = "priority", nullable = true, columnDefinition = "VARCHAR(50)")
    private String priority;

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

    public LabOrderItem() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getLabOrderId() { return labOrderId; }
    public void setLabOrderId(UUID labOrderId) { this.labOrderId = labOrderId; }

    public UUID getLabTestMasterId() { return labTestMasterId; }
    public void setLabTestMasterId(UUID labTestMasterId) { this.labTestMasterId = labTestMasterId; }

    public String getTestCodeSnapshot() { return testCodeSnapshot; }
    public void setTestCodeSnapshot(String testCodeSnapshot) { this.testCodeSnapshot = testCodeSnapshot; }

    public String getTestNameSnapshot() { return testNameSnapshot; }
    public void setTestNameSnapshot(String testNameSnapshot) { this.testNameSnapshot = testNameSnapshot; }

    public BigDecimal getPriceSnapshot() { return priceSnapshot; }
    public void setPriceSnapshot(BigDecimal priceSnapshot) { this.priceSnapshot = priceSnapshot; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}

package com.hms.modules.metering.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable visit usage record. One row per metered consultation encounter.
 * The {@code meteringKey} provides idempotency: a unique constraint prevents
 * double-counting on retries, webhook replays, or service restarts. A partial
 * unique constraint on (encounter_id, branch_id) where reversal_of IS NULL
 * further guards against concurrent duplicate processing at the database level.
 *
 * <p>Records are never deleted or updated (except for legitimate reversal rows
 * which are new rows with reversal_of pointing to the original). Historical
 * billing records remain immutable.</p>
 */
@Entity
@Table(name = "visit_usage_records")
public class VisitUsage {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = false, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "subscription_id", nullable = false, columnDefinition = "UUID")
    private UUID subscriptionId;

    @Column(name = "encounter_id", nullable = false, columnDefinition = "UUID")
    private UUID encounterId;

    @Column(name = "metering_key", nullable = false, length = 200)
    private String meteringKey;

    @Column(name = "billing_period_start", columnDefinition = "TIMESTAMPTZ")
    private Instant billingPeriodStart;

    @Column(name = "billing_period_end", columnDefinition = "TIMESTAMPTZ")
    private Instant billingPeriodEnd;

    @Column(name = "visit_count", nullable = false)
    private Integer visitCount = 1;

    @Column(name = "reversal_of", columnDefinition = "UUID")
    private UUID reversalOf;

    @Column(name = "metered_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant meteredAt;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public VisitUsage() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getSubscriptionId() { return subscriptionId; }
    public void setSubscriptionId(UUID subscriptionId) { this.subscriptionId = subscriptionId; }

    public UUID getEncounterId() { return encounterId; }
    public void setEncounterId(UUID encounterId) { this.encounterId = encounterId; }

    public String getMeteringKey() { return meteringKey; }
    public void setMeteringKey(String meteringKey) { this.meteringKey = meteringKey; }

    public Instant getBillingPeriodStart() { return billingPeriodStart; }
    public void setBillingPeriodStart(Instant billingPeriodStart) { this.billingPeriodStart = billingPeriodStart; }

    public Instant getBillingPeriodEnd() { return billingPeriodEnd; }
    public void setBillingPeriodEnd(Instant billingPeriodEnd) { this.billingPeriodEnd = billingPeriodEnd; }

    public Integer getVisitCount() { return visitCount; }
    public void setVisitCount(Integer visitCount) { this.visitCount = visitCount; }

    public UUID getReversalOf() { return reversalOf; }
    public void setReversalOf(UUID reversalOf) { this.reversalOf = reversalOf; }

    public Instant getMeteredAt() { return meteredAt; }
    public void setMeteredAt(Instant meteredAt) { this.meteredAt = meteredAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

package com.hms.modules.subscription.entity;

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
@Table(name = "subscriptions")
public class Subscription {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "code", nullable = false, length = 50, updatable = false)
    private String code;

    @Column(name = "organization_id", nullable = false, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "plan_id", nullable = false, columnDefinition = "UUID")
    private UUID planId;

    @Column(name = "status", nullable = false, columnDefinition = "VARCHAR(30)")
    private String status;

    @Column(name = "start_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant startAt;

    @Column(name = "trial_end_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant trialEndAt;

    @Column(name = "current_period_start", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant currentPeriodStart;

    @Column(name = "current_period_end", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant currentPeriodEnd;

    @Column(name = "cancelled_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant cancelledAt;

    @Column(name = "expired_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant expiredAt;

    @Column(name = "price_snapshot", nullable = false, columnDefinition = "NUMERIC(19,4)")
    private BigDecimal priceSnapshot;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency_code", nullable = false, columnDefinition = "CHAR(3)")
    private String currencyCode;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @Column(name = "activation_requested_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant activationRequestedAt;

    @Column(name = "activation_requested_by", nullable = true, columnDefinition = "UUID")
    private UUID activationRequestedBy;

    @Column(name = "activation_workflow", nullable = true, length = 40)
    private String activationWorkflow;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public Subscription() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getPlanId() { return planId; }
    public void setPlanId(UUID planId) { this.planId = planId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getStartAt() { return startAt; }
    public void setStartAt(Instant startAt) { this.startAt = startAt; }

    public Instant getTrialEndAt() { return trialEndAt; }
    public void setTrialEndAt(Instant trialEndAt) { this.trialEndAt = trialEndAt; }

    public Instant getCurrentPeriodStart() { return currentPeriodStart; }
    public void setCurrentPeriodStart(Instant currentPeriodStart) { this.currentPeriodStart = currentPeriodStart; }

    public Instant getCurrentPeriodEnd() { return currentPeriodEnd; }
    public void setCurrentPeriodEnd(Instant currentPeriodEnd) { this.currentPeriodEnd = currentPeriodEnd; }

    public Instant getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(Instant cancelledAt) { this.cancelledAt = cancelledAt; }

    public Instant getExpiredAt() { return expiredAt; }
    public void setExpiredAt(Instant expiredAt) { this.expiredAt = expiredAt; }

    public BigDecimal getPriceSnapshot() { return priceSnapshot; }
    public void setPriceSnapshot(BigDecimal priceSnapshot) { this.priceSnapshot = priceSnapshot; }

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Instant getActivationRequestedAt() { return activationRequestedAt; }
    public void setActivationRequestedAt(Instant activationRequestedAt) { this.activationRequestedAt = activationRequestedAt; }

    public UUID getActivationRequestedBy() { return activationRequestedBy; }
    public void setActivationRequestedBy(UUID activationRequestedBy) { this.activationRequestedBy = activationRequestedBy; }

    public String getActivationWorkflow() { return activationWorkflow; }
    public void setActivationWorkflow(String activationWorkflow) { this.activationWorkflow = activationWorkflow; }

}

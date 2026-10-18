package com.hms.onboarding.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * FLOW-03 branch onboarding workflow record. Created atomically when a hospital owner
 * creates a new branch together with a visit-based subscription plan and the prospective
 * hospital administrator's email.
 *
 * <p>The {@code adminEmail} is immutable after creation: checkout, payment, and invitation
 * endpoints must never mutate it. The invitation recipient is always derived from this
 * persisted value. If an email correction is required, a separate explicitly authorized
 * correction workflow must be used.</p>
 *
 * <p>Status lifecycle:
 * {@code PENDING_PAYMENT} → {@code PAID} (verified payment) → {@code ACTIVATED}
 * → {@code INVITED} (invitation sent) → {@code ACCEPTED} (admin accepted).
 * {@code PAYMENT_FAILED} and {@code CANCELLED} are terminal-ish states that keep
 * the invitation locked. An organization with an already-paid active subscription
 * may skip payment and go straight to {@code ACTIVATED}.</p>
 */
@Entity
@Table(name = "branch_onboarding")
public class BranchOnboarding {

    public static final String STATUS_PENDING_PAYMENT = "PENDING_PAYMENT";
    public static final String STATUS_PAYMENT_FAILED = "PAYMENT_FAILED";
    public static final String STATUS_PAID = "PAID";
    public static final String STATUS_ACTIVATED = "ACTIVATED";
    public static final String STATUS_INVITED = "INVITED";
    public static final String STATUS_ACCEPTED = "ACCEPTED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = false, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "plan_id", nullable = false, columnDefinition = "UUID")
    private UUID planId;

    @Column(name = "subscription_id", nullable = true, columnDefinition = "UUID")
    private UUID subscriptionId;

    @Column(name = "invoice_id", nullable = true, columnDefinition = "UUID")
    private UUID invoiceId;

    @Column(name = "payment_id", nullable = true, columnDefinition = "UUID")
    private UUID paymentId;

    /** Immutable after insert. The invitation recipient is always derived from this value. */
    @Column(name = "admin_email", nullable = false, length = 255)
    private String adminEmail;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "branch_name_snapshot", nullable = false, length = 200)
    private String branchNameSnapshot;

    @Column(name = "plan_name_snapshot", length = 100)
    private String planNameSnapshot;

    @Column(name = "amount_due", columnDefinition = "NUMERIC(19,4)")
    private BigDecimal amountDue;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency_code", length = 3)
    private String currencyCode;

    @Column(name = "payment_reference", length = 255)
    private String paymentReference;

    @Column(name = "invitation_id", columnDefinition = "UUID")
    private UUID invitationId;

    @Column(name = "activated_at", columnDefinition = "TIMESTAMPTZ")
    private Instant activatedAt;

    @Column(name = "invited_at", columnDefinition = "TIMESTAMPTZ")
    private Instant invitedAt;

    @Column(name = "cancelled_at", columnDefinition = "TIMESTAMPTZ")
    private Instant cancelledAt;

    @Column(name = "created_by", columnDefinition = "UUID")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public BranchOnboarding() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getPlanId() { return planId; }
    public void setPlanId(UUID planId) { this.planId = planId; }

    public UUID getSubscriptionId() { return subscriptionId; }
    public void setSubscriptionId(UUID subscriptionId) { this.subscriptionId = subscriptionId; }

    public UUID getInvoiceId() { return invoiceId; }
    public void setInvoiceId(UUID invoiceId) { this.invoiceId = invoiceId; }

    public UUID getPaymentId() { return paymentId; }
    public void setPaymentId(UUID paymentId) { this.paymentId = paymentId; }

    public String getAdminEmail() { return adminEmail; }
    public void setAdminEmail(String adminEmail) { this.adminEmail = adminEmail; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getBranchNameSnapshot() { return branchNameSnapshot; }
    public void setBranchNameSnapshot(String branchNameSnapshot) { this.branchNameSnapshot = branchNameSnapshot; }

    public String getPlanNameSnapshot() { return planNameSnapshot; }
    public void setPlanNameSnapshot(String planNameSnapshot) { this.planNameSnapshot = planNameSnapshot; }

    public BigDecimal getAmountDue() { return amountDue; }
    public void setAmountDue(BigDecimal amountDue) { this.amountDue = amountDue; }

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public String getPaymentReference() { return paymentReference; }
    public void setPaymentReference(String paymentReference) { this.paymentReference = paymentReference; }

    public UUID getInvitationId() { return invitationId; }
    public void setInvitationId(UUID invitationId) { this.invitationId = invitationId; }

    public Instant getActivatedAt() { return activatedAt; }
    public void setActivatedAt(Instant activatedAt) { this.activatedAt = activatedAt; }

    public Instant getInvitedAt() { return invitedAt; }
    public void setInvitedAt(Instant invitedAt) { this.invitedAt = invitedAt; }

    public Instant getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(Instant cancelledAt) { this.cancelledAt = cancelledAt; }

    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    /** The invitation is unlocked only after verified payment (or inherited entitlement). */
    public boolean isInvitationUnlocked() {
        return STATUS_ACTIVATED.equals(status)
                || STATUS_INVITED.equals(status)
                || STATUS_ACCEPTED.equals(status);
    }

    public boolean isTerminal() {
        return STATUS_ACCEPTED.equals(status) || STATUS_CANCELLED.equals(status);
    }
}

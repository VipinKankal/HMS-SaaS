package com.hms.modules.subscription.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "subscription_activations")
public class SubscriptionActivation {

    @Id
    @Column(name = "id", columnDefinition = "UUID")
    private UUID id;

    @Column(name = "subscription_id", nullable = false, columnDefinition = "UUID")
    private UUID subscriptionId;

    @Column(name = "organization_id", nullable = false, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "activated_by_user_id", nullable = false, columnDefinition = "UUID")
    private UUID activatedByUserId;

    @Column(name = "activated_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant activatedAt;

    @Column(name = "first_login_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant firstLoginAt;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        Instant now = Instant.now();
        createdAt = now;
        if (activatedAt == null) {
            activatedAt = now;
        }
        if (firstLoginAt == null) {
            firstLoginAt = now;
        }
    }

    public SubscriptionActivation() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getSubscriptionId() { return subscriptionId; }
    public void setSubscriptionId(UUID subscriptionId) { this.subscriptionId = subscriptionId; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getActivatedByUserId() { return activatedByUserId; }
    public void setActivatedByUserId(UUID activatedByUserId) { this.activatedByUserId = activatedByUserId; }

    public Instant getActivatedAt() { return activatedAt; }
    public void setActivatedAt(Instant activatedAt) { this.activatedAt = activatedAt; }

    public Instant getFirstLoginAt() { return firstLoginAt; }
    public void setFirstLoginAt(Instant firstLoginAt) { this.firstLoginAt = firstLoginAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

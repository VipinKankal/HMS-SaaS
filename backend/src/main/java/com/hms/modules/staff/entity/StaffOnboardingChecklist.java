package com.hms.modules.staff.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Onboarding progress for a staff member. Checkpoints marked "derived" are computed from
 * authoritative backend records and cannot be set manually through the checklist API.
 */
@Entity
@Table(name = "staff_onboarding_checklists")
public class StaffOnboardingChecklist {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = false, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "user_id", nullable = false, columnDefinition = "UUID")
    private UUID userId;

    @Column(name = "profile_created", nullable = false)
    private Boolean profileCreated;

    @Column(name = "role_assigned", nullable = false)
    private Boolean roleAssigned;

    @Column(name = "invitation_accepted", nullable = false)
    private Boolean invitationAccepted;

    @Column(name = "account_activated", nullable = false)
    private Boolean accountActivated;

    @Column(name = "documents_verified", nullable = false)
    private Boolean documentsVerified;

    @Column(name = "orientation_completed", nullable = false)
    private Boolean orientationCompleted;

    @Column(name = "orientation_completed_by", nullable = true, columnDefinition = "UUID")
    private UUID orientationCompletedBy;

    @Column(name = "orientation_completed_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant orientationCompletedAt;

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

    public StaffOnboardingChecklist() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }

    public Boolean getProfileCreated() { return profileCreated; }
    public void setProfileCreated(Boolean profileCreated) { this.profileCreated = profileCreated; }

    public Boolean getRoleAssigned() { return roleAssigned; }
    public void setRoleAssigned(Boolean roleAssigned) { this.roleAssigned = roleAssigned; }

    public Boolean getInvitationAccepted() { return invitationAccepted; }
    public void setInvitationAccepted(Boolean invitationAccepted) { this.invitationAccepted = invitationAccepted; }

    public Boolean getAccountActivated() { return accountActivated; }
    public void setAccountActivated(Boolean accountActivated) { this.accountActivated = accountActivated; }

    public Boolean getDocumentsVerified() { return documentsVerified; }
    public void setDocumentsVerified(Boolean documentsVerified) { this.documentsVerified = documentsVerified; }

    public Boolean getOrientationCompleted() { return orientationCompleted; }
    public void setOrientationCompleted(Boolean orientationCompleted) { this.orientationCompleted = orientationCompleted; }

    public UUID getOrientationCompletedBy() { return orientationCompletedBy; }
    public void setOrientationCompletedBy(UUID orientationCompletedBy) { this.orientationCompletedBy = orientationCompletedBy; }

    public Instant getOrientationCompletedAt() { return orientationCompletedAt; }
    public void setOrientationCompletedAt(Instant orientationCompletedAt) { this.orientationCompletedAt = orientationCompletedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}

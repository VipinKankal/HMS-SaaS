package com.hms.modules.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Recovery code for MFA. Each code is single-use and stored as a BCrypt hash.
 */
@Entity
@Table(name = "user_mfa_recovery_codes")
public class RecoveryCode {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "user_mfa_id", nullable = false, columnDefinition = "UUID")
    private UUID userMfaId;

    @Column(name = "code_hash", nullable = false, columnDefinition = "VARCHAR(100)")
    private String codeHash;

    @Column(name = "used_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant usedAt;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public RecoveryCode() { }

    public RecoveryCode(UUID userMfaId, String codeHash) {
        this.userMfaId = userMfaId;
        this.codeHash = codeHash;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getUserMfaId() { return userMfaId; }
    public void setUserMfaId(UUID userMfaId) { this.userMfaId = userMfaId; }

    public String getCodeHash() { return codeHash; }
    public void setCodeHash(String codeHash) { this.codeHash = codeHash; }

    public Instant getUsedAt() { return usedAt; }
    public void setUsedAt(Instant usedAt) { this.usedAt = usedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public boolean isUsed() {
        return usedAt != null;
    }
}
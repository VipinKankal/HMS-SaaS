package com.hms.modules.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/**
 * Per-user multi-factor credential (spec 74). The TOTP shared secret is stored
 * AES-256-GCM encrypted; it is only usable while {@code enabled} is true.
 * The {@code last_verified_counter} is used for replay protection and is
 * updated atomically on successful TOTP verification.
 */
@Entity
@Table(name = "user_mfa")
public class UserMfa {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, columnDefinition = "UUID")
    private UUID userId;

    @Column(name = "method", nullable = false, columnDefinition = "VARCHAR(20)")
    private String method;

    @Column(name = "secret_encrypted", nullable = false, columnDefinition = "VARCHAR(1000)")
    private String secretEncrypted;

    @Column(name = "enabled", nullable = false, columnDefinition = "BOOLEAN")
    private Boolean enabled;

    @Column(name = "confirmed_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant confirmedAt;

    @Column(name = "last_used_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant lastUsedAt;

    @Column(name = "last_verified_counter", nullable = true, columnDefinition = "BIGINT")
    private Long lastVerifiedCounter;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false, columnDefinition = "BIGINT")
    private Long version;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public UserMfa() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }

    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }

    public String getSecretEncrypted() { return secretEncrypted; }
    public void setSecretEncrypted(String secretEncrypted) { this.secretEncrypted = secretEncrypted; }

    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }

    public Instant getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(Instant confirmedAt) { this.confirmedAt = confirmedAt; }

    public Instant getLastUsedAt() { return lastUsedAt; }
    public void setLastUsedAt(Instant lastUsedAt) { this.lastUsedAt = lastUsedAt; }

    public Long getLastVerifiedCounter() { return lastVerifiedCounter; }
    public void setLastVerifiedCounter(Long lastVerifiedCounter) { this.lastVerifiedCounter = lastVerifiedCounter; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
package com.hms.modules.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, columnDefinition = "UUID")
    private UUID userId;

    @Column(name = "token_version", nullable = false)
    private long tokenVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_protocol", nullable = false, length = 32)
    private SessionProtocol sessionProtocol = SessionProtocol.LEGACY;

    public long getTokenVersion() { return tokenVersion; }
    public void setTokenVersion(long tokenVersion) { this.tokenVersion = tokenVersion; }
    public SessionProtocol getSessionProtocol() { return sessionProtocol; }
    public void setSessionProtocol(SessionProtocol sessionProtocol) { this.sessionProtocol = sessionProtocol; }

    @Column(name = "token_hash", nullable = false, columnDefinition = "VARCHAR(500)")
    private String tokenHash;

    @Column(name = "expires_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant expiresAt;

    @Column(name = "revoked_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "last_used_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant lastUsedAt;

    @Column(name = "idle_expires_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant idleExpiresAt;

    @Column(name = "absolute_expires_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant absoluteExpiresAt;

    @Column(name = "last_activity_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant lastActivityAt;

    @Column(name = "recovery_secret_hash", nullable = true, columnDefinition = "VARCHAR(64)")
    private String recoverySecretHash;

    @Column(name = "recovery_issued_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant recoveryIssuedAt;

    @Column(name = "recovery_expires_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant recoveryExpiresAt;

    @Column(name = "ip_address", nullable = true, columnDefinition = "VARCHAR(100)")
    private String ipAddress;

    @Column(name = "user_agent", nullable = true, columnDefinition = "TEXT")
    private String userAgent;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public RefreshToken() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }

    public String getTokenHash() { return tokenHash; }
    public void setTokenHash(String tokenHash) { this.tokenHash = tokenHash; }

    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }

    public Instant getRevokedAt() { return revokedAt; }
    public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getLastUsedAt() { return lastUsedAt; }
    public void setLastUsedAt(Instant lastUsedAt) { this.lastUsedAt = lastUsedAt; }

    public Instant getIdleExpiresAt() { return idleExpiresAt; }
    public void setIdleExpiresAt(Instant idleExpiresAt) { this.idleExpiresAt = idleExpiresAt; }

    public Instant getAbsoluteExpiresAt() { return absoluteExpiresAt; }
    public void setAbsoluteExpiresAt(Instant absoluteExpiresAt) { this.absoluteExpiresAt = absoluteExpiresAt; }

    public Instant getLastActivityAt() { return lastActivityAt; }
    public void setLastActivityAt(Instant lastActivityAt) { this.lastActivityAt = lastActivityAt; }

    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }

    public String getUserAgent() { return userAgent; }
    public void setUserAgent(String userAgent) { this.userAgent = userAgent; }

    public String getRecoverySecretHash() { return recoverySecretHash; }
    public void setRecoverySecretHash(String recoverySecretHash) { this.recoverySecretHash = recoverySecretHash; }

    public Instant getRecoveryIssuedAt() { return recoveryIssuedAt; }
    public void setRecoveryIssuedAt(Instant recoveryIssuedAt) { this.recoveryIssuedAt = recoveryIssuedAt; }

    public Instant getRecoveryExpiresAt() { return recoveryExpiresAt; }
    public void setRecoveryExpiresAt(Instant recoveryExpiresAt) { this.recoveryExpiresAt = recoveryExpiresAt; }

    public enum SessionProtocol {
        LEGACY,
        HOSPITAL_V2
    }
}

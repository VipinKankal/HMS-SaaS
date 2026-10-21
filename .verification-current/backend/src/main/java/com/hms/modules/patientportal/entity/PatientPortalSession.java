package com.hms.modules.patientportal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "patient_portal_sessions")
public class PatientPortalSession {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "portal_account_id", nullable = true, columnDefinition = "UUID")
    private UUID portalAccountId;

    @Column(name = "token_hash", nullable = true, columnDefinition = "VARCHAR(500)")
    private String tokenHash;

    @Column(name = "expires_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant expiresAt;

    @Column(name = "revoked_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant revokedAt;

    @Column(name = "ip_address", nullable = true, columnDefinition = "VARCHAR(100)")
    private String ipAddress;

    @Column(name = "user_agent", nullable = true, columnDefinition = "TEXT")
    private String userAgent;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "last_used_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant lastUsedAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public PatientPortalSession() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getPortalAccountId() { return portalAccountId; }
    public void setPortalAccountId(UUID portalAccountId) { this.portalAccountId = portalAccountId; }

    public String getTokenHash() { return tokenHash; }
    public void setTokenHash(String tokenHash) { this.tokenHash = tokenHash; }

    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }

    public Instant getRevokedAt() { return revokedAt; }
    public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }

    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }

    public String getUserAgent() { return userAgent; }
    public void setUserAgent(String userAgent) { this.userAgent = userAgent; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getLastUsedAt() { return lastUsedAt; }
    public void setLastUsedAt(Instant lastUsedAt) { this.lastUsedAt = lastUsedAt; }

}
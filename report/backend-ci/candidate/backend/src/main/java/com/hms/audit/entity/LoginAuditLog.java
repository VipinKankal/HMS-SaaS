package com.hms.modules.audit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "login_audit_logs")
public class LoginAuditLog {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = true, columnDefinition = "UUID")
    private UUID userId;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "email_attempted", nullable = true, columnDefinition = "VARCHAR(255)")
    private String emailAttempted;

    @Column(name = "event_type", nullable = false, columnDefinition = "VARCHAR(50)")
    private String eventType;

    @Column(name = "success", nullable = false, columnDefinition = "BOOLEAN")
    private Boolean success;

    @Column(name = "failure_reason", nullable = true, columnDefinition = "VARCHAR(255)")
    private String failureReason;

    @Column(name = "ip_address", nullable = true, columnDefinition = "VARCHAR(100)")
    private String ipAddress;

    @Column(name = "user_agent", nullable = true, columnDefinition = "TEXT")
    private String userAgent;

    @Column(name = "request_id", nullable = true, columnDefinition = "VARCHAR(100)")
    private String requestId;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public LoginAuditLog() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public String getEmailAttempted() { return emailAttempted; }
    public void setEmailAttempted(String emailAttempted) { this.emailAttempted = emailAttempted; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }

    public Boolean getSuccess() { return success; }
    public void setSuccess(Boolean success) { this.success = success; }

    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }

    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }

    public String getUserAgent() { return userAgent; }
    public void setUserAgent(String userAgent) { this.userAgent = userAgent; }

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

}
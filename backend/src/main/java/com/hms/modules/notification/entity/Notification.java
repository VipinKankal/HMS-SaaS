package com.hms.modules.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "notifications")
public class Notification {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "user_id", nullable = true, columnDefinition = "UUID")
    private UUID userId;

    @Column(name = "patient_id", nullable = true, columnDefinition = "UUID")
    private UUID patientId;

    @Column(name = "template_id", nullable = true, columnDefinition = "UUID")
    private UUID templateId;

    @Column(name = "event_type", nullable = true, columnDefinition = "VARCHAR(100)")
    private String eventType;

    @Column(name = "channel", nullable = true, columnDefinition = "VARCHAR(30)")
    private String channel;

    @Column(name = "title", nullable = true, columnDefinition = "VARCHAR(500)")
    private String title;

    @Column(name = "body", nullable = true, columnDefinition = "TEXT")
    private String body;

    @Column(name = "recipient", nullable = true, columnDefinition = "VARCHAR(255)")
    private String recipient;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(40)")
    private String status;

    @Column(name = "attempt_count", nullable = false, columnDefinition = "INTEGER")
    private Integer attemptCount = 0;

    @Column(name = "max_attempts", nullable = false, columnDefinition = "INTEGER")
    private Integer maxAttempts = 3;

    @Column(name = "next_attempt_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant nextAttemptAt;

    @Column(name = "last_error", nullable = true, columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "scheduled_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant scheduledAt;

    @Column(name = "sent_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant sentAt;

    @Column(name = "read_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant readAt;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public Notification() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }

    public UUID getPatientId() { return patientId; }
    public void setPatientId(UUID patientId) { this.patientId = patientId; }

    public UUID getTemplateId() { return templateId; }
    public void setTemplateId(UUID templateId) { this.templateId = templateId; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }

    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRecipient() { return recipient; }
    public void setRecipient(String recipient) { this.recipient = recipient; }

    public Integer getAttemptCount() { return attemptCount; }
    public void setAttemptCount(Integer attemptCount) { this.attemptCount = attemptCount; }

    public Integer getMaxAttempts() { return maxAttempts; }
    public void setMaxAttempts(Integer maxAttempts) { this.maxAttempts = maxAttempts; }

    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public void setNextAttemptAt(Instant nextAttemptAt) { this.nextAttemptAt = nextAttemptAt; }

    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }

    public Instant getScheduledAt() { return scheduledAt; }
    public void setScheduledAt(Instant scheduledAt) { this.scheduledAt = scheduledAt; }

    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant sentAt) { this.sentAt = sentAt; }

    public Instant getReadAt() { return readAt; }
    public void setReadAt(Instant readAt) { this.readAt = readAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

}
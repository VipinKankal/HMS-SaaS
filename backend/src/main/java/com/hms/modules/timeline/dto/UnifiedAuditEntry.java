package com.hms.modules.timeline.dto;

import java.util.UUID;
import java.time.Instant;

public record UnifiedAuditEntry(UUID id, UUID correlationId,
                                UUID organizationId, UUID branchId,
                                UUID actorId, String actorRole, String action,
                                String module, String entityType, UUID entityId,
                                String outcome, Instant createdAt) {}

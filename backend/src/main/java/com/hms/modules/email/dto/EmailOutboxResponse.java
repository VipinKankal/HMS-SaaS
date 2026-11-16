package com.hms.modules.email.dto;

import java.util.UUID;
import java.time.Instant;

public record EmailOutboxResponse(UUID id, String recipientEmail, String recipientName,
                                  String templateCode, String subject, String status,
                                  Instant scheduledAt, Instant sentAt,
                                  UUID correlationId, String correlationType,
                                  UUID organizationId, UUID branchId,
                                  UUID actorId, Instant createdAt) {}

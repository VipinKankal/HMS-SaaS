package com.hms.modules.auth.dto.response;

import java.time.Instant;
import java.util.UUID;

public record LoginHistoryResponse(UUID id, String eventType, String outcome, String failureReason,
                                   String ipAddress, String location, String userAgent, String requestId, Instant createdAt) { }

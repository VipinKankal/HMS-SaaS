package com.hms.modules.hospitalurl.dto;

import java.util.UUID;
import java.time.Instant;

public record HospitalUrlHistoryResponse(UUID id, String action, String oldStatus, String newStatus,
                                         UUID actorId, String actorRole, Instant createdAt) {}

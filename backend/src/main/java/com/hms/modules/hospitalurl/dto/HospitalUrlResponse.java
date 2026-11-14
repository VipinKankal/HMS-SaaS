package com.hms.modules.hospitalurl.dto;

import java.util.UUID;
import java.time.Instant;

public record HospitalUrlResponse(UUID id, UUID organizationId, String urlSlug, String fullUrl,
                                  String status, Instant reservedAt,
                                  Instant activatedAt, Instant lockedAt,
                                  Instant unlockedAt, UUID lockedBy) {}

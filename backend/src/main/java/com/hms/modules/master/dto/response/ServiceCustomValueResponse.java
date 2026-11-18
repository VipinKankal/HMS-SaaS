package com.hms.modules.master.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ServiceCustomValueResponse(UUID id, UUID serviceId, String fieldKey,
                                         String customValue, Instant createdAt) { }

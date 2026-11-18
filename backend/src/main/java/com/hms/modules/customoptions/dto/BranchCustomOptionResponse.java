package com.hms.modules.customoptions.dto;

import java.time.Instant;
import java.util.UUID;

public record BranchCustomOptionResponse(
        UUID id,
        UUID branchId,
        String fieldKey,
        String optionValue,
        String status,
        Instant createdAt,
        Instant updatedAt) { }

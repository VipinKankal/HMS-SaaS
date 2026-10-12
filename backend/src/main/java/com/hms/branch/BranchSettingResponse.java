package com.hms.branch;

import java.time.Instant;
import java.util.UUID;

public record BranchSettingResponse(
        UUID id,
        UUID branchId,
        String displayName,
        String logoUrl,
        String timezone,
        String receiptPrefix,
        String invoicePrefix,
        Instant createdAt,
        Instant updatedAt
) { }

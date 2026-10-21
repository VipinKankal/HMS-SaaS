package com.hms.modules.branch.dto.request;

import jakarta.validation.constraints.Size;

public record BranchSettingRequest(
        @Size(max = 250) String displayName,
        @Size(max = 500) String logoUrl,
        @Size(max = 100) String timezone,
        @Size(max = 30) String receiptPrefix,
        @Size(max = 30) String invoicePrefix
) { }

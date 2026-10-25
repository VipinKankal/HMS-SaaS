package com.hms.modules.laboratory.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LabTaxRuleResponse(
        UUID id,
        UUID organizationId,
        String ruleName,
        String serviceCategory,
        BigDecimal applicableRate,
        Instant effectiveFrom,
        UUID branchId,
        String exemptionClassification,
        Integer version,
        String status,
        UUID createdBy,
        Instant createdAt
) { }

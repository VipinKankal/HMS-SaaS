package com.hms.modules.saasbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record SaasReportSummary(
        Instant generatedAt,
        UUID companyId,
        long count,
        BigDecimal totalAmount,
        Map<String, Long> byStatus
) { }

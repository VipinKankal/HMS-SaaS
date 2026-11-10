package com.hms.modules.saasbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public record SaasReportSummary(
        Instant generatedAt,
        long count,
        BigDecimal totalAmount,
        Map<String, Long> byStatus
) { }

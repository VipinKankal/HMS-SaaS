package com.hms.roles.superadmin.plans.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.List;

public record PlanResponse(
        UUID id,
        UUID companyId,
        String name,
        String code,
        String description,
        String billingCycle,
        Integer durationMonths,
        BigDecimal price,
        BigDecimal yearlyPrice,
        String currencyCode,
        Integer trialDays,
        Integer monthlyVisitLimit,
        Integer userLimit,
        String status,
        List<String> modules,
        Instant createdAt,
        Instant updatedAt,
        String category,
        BigDecimal setupFee,
        BigDecimal discountPercent,
        BigDecimal taxPercent,
        Integer gracePeriodDays,
        Integer yearlyVisitLimit,
        Integer storageLimitGb,
        BigDecimal discountAmount,
        BigDecimal gstAmount,
        BigDecimal finalPayable,
        BigDecimal monthlyEquivalent
) {
    public PlanResponse(UUID id, UUID companyId, String name, String code, String description,
                        String billingCycle, BigDecimal price, String currencyCode, Integer trialDays,
                        Integer monthlyVisitLimit, Integer userLimit, String status, Instant createdAt,
                        Instant updatedAt) {
        this(id, companyId, name, code, description, billingCycle, 1, price, null, currencyCode, trialDays,
                monthlyVisitLimit, userLimit, status, List.of(), createdAt, updatedAt, "STANDARD", null, null, null, 0, null, 1, BigDecimal.ZERO, BigDecimal.ZERO, price, price);
    }
}

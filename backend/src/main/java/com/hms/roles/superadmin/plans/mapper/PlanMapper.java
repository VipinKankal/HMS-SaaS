package com.hms.roles.superadmin.plans.mapper;

import com.hms.roles.superadmin.plans.dto.PlanRequest;
import com.hms.roles.superadmin.plans.dto.PlanResponse;
import com.hms.roles.superadmin.plans.entity.Plan;
import java.util.List;
import com.hms.roles.superadmin.plans.service.PlanPricingCalculator;
public final class PlanMapper {

    private PlanMapper() { }

    public static PlanResponse toResponse(Plan entity) {
        var pricing = PlanPricingCalculator.calculate(entity.getPrice(), entity.getTaxPercent(), entity.getDiscountPercent(), entity.getSetupFee());
        int duration = entity.getDurationMonths() != null ? entity.getDurationMonths() : ("YEARLY".equals(entity.getBillingCycle()) ? 12 : "QUARTERLY".equals(entity.getBillingCycle()) ? 3 : 1);
        var monthlyEquivalent = pricing.finalPayable().subtract(pricing.setupFee()).divide(java.math.BigDecimal.valueOf(duration), 2, java.math.RoundingMode.HALF_UP);
        return new PlanResponse(
                entity.getId(),
                entity.getCompany() == null ? null : entity.getCompany().getId(),
                entity.getName(),
                entity.getCode(),
                entity.getDescription(),
                entity.getBillingCycle(), entity.getDurationMonths(),
                entity.getPrice(),
                entity.getYearlyPrice(),
                entity.getCurrencyCode(),
                entity.getTrialDays(),
                entity.getMonthlyVisitLimit(),
                entity.getUserLimit(),
                entity.getStatus(),
                entity.getModules() == null ? List.of() : entity.getModules(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(), entity.getCategory(), entity.getSetupFee(), entity.getDiscountPercent(),
                entity.getTaxPercent(), entity.getGracePeriodDays(), entity.getYearlyVisitLimit(), entity.getStorageLimitGb(),
                pricing.discountAmount(), pricing.gstAmount(), pricing.finalPayable(), monthlyEquivalent);
    }

    public static void apply(Plan entity, PlanRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setDescription(request.description());
        entity.setBillingCycle(request.billingCycle());
        entity.setDurationMonths(request.durationMonths() == null ? ("YEARLY".equals(request.billingCycle()) ? 12 : "QUARTERLY".equals(request.billingCycle()) ? 3 : 1) : request.durationMonths());
        entity.setPrice(request.price());
        entity.setYearlyPrice(request.yearlyPrice());
        entity.setCurrencyCode(request.currencyCode());
        entity.setTrialDays(request.trialDays());
        entity.setMonthlyVisitLimit(request.monthlyVisitLimit());
        entity.setUserLimit(request.userLimit());
        entity.setModules(request.modules() == null ? List.of() : request.modules());
        entity.setStatus(request.status() == null || request.status().isBlank() ? "ACTIVE" : request.status());
        entity.setCategory(request.category() == null || request.category().isBlank() ? "STANDARD" : request.category());
        entity.setSetupFee(request.setupFee());
        entity.setDiscountPercent(request.discountPercent());
        entity.setTaxPercent(request.taxPercent());
        entity.setGracePeriodDays(request.gracePeriodDays() == null ? 0 : request.gracePeriodDays());
        entity.setYearlyVisitLimit(request.yearlyVisitLimit());
        entity.setStorageLimitGb(request.storageLimitGb() == null ? 1 : request.storageLimitGb());
    }
}

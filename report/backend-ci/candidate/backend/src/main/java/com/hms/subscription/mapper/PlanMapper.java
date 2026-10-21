package com.hms.subscription.mapper;

import com.hms.subscription.dto.request.PlanRequest;
import com.hms.subscription.dto.response.PlanResponse;
import com.hms.subscription.entity.Plan;
public final class PlanMapper {

    private PlanMapper() { }

    public static PlanResponse toResponse(Plan entity) {
        return new PlanResponse(
                entity.getId(),
                entity.getCompany() == null ? null : entity.getCompany().getId(),
                entity.getName(),
                entity.getCode(),
                entity.getDescription(),
                entity.getBillingCycle(),
                entity.getPrice(),
                entity.getCurrencyCode(),
                entity.getTrialDays(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public static void apply(Plan entity, PlanRequest request) {
        entity.setName(request.name());
        entity.setCode(request.code());
        entity.setDescription(request.description());
        entity.setBillingCycle(request.billingCycle());
        entity.setPrice(request.price());
        entity.setCurrencyCode(request.currencyCode());
        entity.setTrialDays(request.trialDays());
        entity.setStatus(request.status() == null || request.status().isBlank() ? "ACTIVE" : request.status());
    }
}

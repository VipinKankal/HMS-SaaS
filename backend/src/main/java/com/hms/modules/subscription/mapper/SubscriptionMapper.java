package com.hms.modules.subscription.mapper;

import java.time.Instant;

import com.hms.modules.subscription.dto.request.SubscriptionRequest;
import com.hms.modules.subscription.dto.response.SubscriptionResponse;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.modules.subscription.entity.Subscription;
public final class SubscriptionMapper {

    private SubscriptionMapper() { }

    public static SubscriptionResponse toResponse(Subscription entity) {
        return new SubscriptionResponse(
                entity.getId(),
                entity.getCode(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getPlanId(),
                entity.getStatus(),
                entity.getStartAt(),
                entity.getTrialEndAt(),
                entity.getCurrentPeriodStart(),
                entity.getCurrentPeriodEnd(),
                entity.getCancelledAt(),
                entity.getExpiredAt(),
                entity.getPriceSnapshot(),
                entity.getCurrencyCode(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getActivationRequestedAt(),
                entity.getActivationRequestedBy());
    }

    public static void apply(Subscription entity, SubscriptionRequest request) {
        entity.setOrganizationId(request.organizationId());
        entity.setBranchId(request.branchId());
        entity.setStatus(request.status() == null || request.status().isBlank() ? "TRIAL" : request.status());
        entity.setStartAt(request.startAt() == null ? Instant.now() : request.startAt());
        entity.setTrialEndAt(request.trialEndAt());
        entity.setCurrentPeriodStart(request.currentPeriodStart());
        entity.setCurrentPeriodEnd(request.currentPeriodEnd());
    }

    public static void applyPricing(Subscription entity, Plan plan, SubscriptionRequest request) {
        entity.setPlanId(plan.getId());
        entity.setPriceSnapshot(plan.getPrice());
        entity.setCurrencyCode(plan.getCurrencyCode());
    }
}

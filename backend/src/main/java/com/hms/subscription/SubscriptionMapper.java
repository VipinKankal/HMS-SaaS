package com.hms.subscription;

import java.time.Instant;

final class SubscriptionMapper {

    private SubscriptionMapper() { }

    static SubscriptionResponse toResponse(Subscription entity) {
        return new SubscriptionResponse(
                entity.getId(),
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
                entity.getUpdatedAt());
    }

    static void apply(Subscription entity, SubscriptionRequest request) {
        entity.setOrganizationId(request.organizationId());
        entity.setBranchId(request.branchId());
        entity.setStatus(request.status() == null || request.status().isBlank() ? "TRIAL" : request.status());
        entity.setStartAt(request.startAt() == null ? Instant.now() : request.startAt());
        entity.setTrialEndAt(request.trialEndAt());
        entity.setCurrentPeriodStart(request.currentPeriodStart());
        entity.setCurrentPeriodEnd(request.currentPeriodEnd());
    }

    static void applyPricing(Subscription entity, Plan plan, SubscriptionRequest request) {
        entity.setPlanId(plan.getId());
        entity.setPriceSnapshot(plan.getPrice());
        entity.setCurrencyCode(plan.getCurrencyCode());
    }
}

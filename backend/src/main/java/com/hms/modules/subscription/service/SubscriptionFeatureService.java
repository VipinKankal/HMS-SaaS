package com.hms.modules.subscription.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.common.exception.BusinessRuleException;
import com.hms.roles.superadmin.features.entity.Feature;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.roles.superadmin.features.repository.FeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanFeatureRepository;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.subscription.security.SubscriptionAccessPolicy;
/**
 * Enforces subscription feature entitlements for other modules.
 * Resolves: active subscription -> plan -> plan_features -> feature.
 */
@Service
public class SubscriptionFeatureService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final List<String> ACTIVE_SUBSCRIPTION_STATUSES = List.of("TRIAL", "ACTIVE");
    private static final String FEATURE_NOT_ENABLED_CODE = "FEATURE_NOT_ENABLED";

    private final SubscriptionRepository subscriptionRepository;
    private final PlanFeatureRepository planFeatureRepository;
    private final FeatureRepository featureRepository;
    private final PlanRepository planRepository;
    private final com.hms.modules.branch.repository.BranchRepository branchRepository;
    private final com.hms.security.AuthorizationService authorization;

    public SubscriptionFeatureService(SubscriptionRepository subscriptionRepository,
                                      PlanFeatureRepository planFeatureRepository,
                                      FeatureRepository featureRepository, PlanRepository planRepository,
                                      com.hms.modules.branch.repository.BranchRepository branchRepository,
                                      com.hms.security.AuthorizationService authorization) {
        this.subscriptionRepository = subscriptionRepository;
        this.planFeatureRepository = planFeatureRepository;
        this.featureRepository = featureRepository;
        this.planRepository = planRepository;
        this.branchRepository = branchRepository;
        this.authorization = authorization;
    }

    @Transactional(readOnly = true)
    public boolean isFeatureEnabled(UUID organizationId, String featureCode) {
        authorization.requireOrganizationMatch(organizationId);
        return isFeatureEnabled(organizationId, authorization.requireBranchId(), featureCode);
    }

    @Transactional(readOnly = true)
    public boolean isFeatureEnabled(UUID organizationId, UUID branchId, String featureCode) {
        if (organizationId == null || branchId == null || featureCode == null || featureCode.isBlank()) {
            return false;
        }
        var branch = branchRepository.findById(branchId).orElse(null);
        if (branch == null || !"ACTIVE".equals(branch.getStatus()) || branch.getOrganization() == null
                || !organizationId.equals(branch.getOrganization().getId())) return false;
        var now = java.time.Instant.now();
        Optional<Subscription> subscription = subscriptionRepository
                .findFirstByOrganizationIdAndBranchIdAndStatusInOrderByStartAtDesc(organizationId, branchId, ACTIVE_SUBSCRIPTION_STATUSES);
        // Fall back to an organization-wide (single-branch) subscription when the branch has none.
        if (subscription.isEmpty() || !SubscriptionAccessPolicy.isCurrent(subscription.get(), now)) {
            subscription = subscriptionRepository
                    .findFirstByOrganizationIdAndBranchIdIsNullAndStatusInOrderByStartAtDesc(
                            organizationId, ACTIVE_SUBSCRIPTION_STATUSES);
        }
        if (subscription.isEmpty() || !SubscriptionAccessPolicy.isCurrent(subscription.get(), now)) {
            return false;
        }
        var plan = planRepository.findById(subscription.get().getPlanId()).orElse(null);
        if (plan == null || !"ACTIVE".equals(plan.getStatus()) || plan.getCompany() == null
                || branch.getOrganization().getCompany() == null
                || !plan.getCompany().getId().equals(branch.getOrganization().getCompany().getId())) return false;
        Optional<Feature> feature = featureRepository.findByCode(featureCode);
        if (feature.isEmpty() || !STATUS_ACTIVE.equals(feature.get().getStatus())) {
            return false;
        }
        return planFeatureRepository.findByPlanIdAndFeatureId(subscription.get().getPlanId(), feature.get().getId())
                .map(value -> value.getEnabled())
                .map(value -> value.booleanValue())
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public void requireFeature(UUID organizationId, String featureCode) {
        if (!isFeatureEnabled(organizationId, featureCode)) {
            throw new BusinessRuleException(FEATURE_NOT_ENABLED_CODE,
                    "Required subscription feature is not enabled: " + featureCode);
        }
    }

    @Transactional(readOnly = true)
    public void requireFeature(UUID organizationId, UUID branchId, String featureCode) {
        if (!isFeatureEnabled(organizationId, branchId, featureCode)) {
            throw new BusinessRuleException(FEATURE_NOT_ENABLED_CODE, "Required subscription feature is not enabled: " + featureCode);
        }
    }
}

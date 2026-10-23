package com.hms.modules.subscription.service;

import com.hms.modules.subscription.dto.response.HospitalAdminSubscriptionAccessResponse;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.onboarding.entity.BranchOnboarding;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.modules.user.entity.UserBranch;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.security.AuthorizationService;
import com.hms.security.rbac.entity.UserRole;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class SubscriptionActivationRequestService {

    private final SubscriptionRepository subscriptions;
    private final UserBranchRepository userBranches;
    private final UserRoleRepository userRoles;
    private final RoleRepository roles;
    private final AuthorizationService authorization;
    private final BranchOnboardingRepository onboardings;
    private final BranchRepository branches;
    private final PlanRepository plans;
    private final NotificationEventPublisher notificationPublisher;

    public SubscriptionActivationRequestService(SubscriptionRepository subscriptions,
                                                UserBranchRepository userBranches,
                                                UserRoleRepository userRoles,
                                                RoleRepository roles,
                                                AuthorizationService authorization,
                                                BranchOnboardingRepository onboardings,
                                                PlanRepository plans,
                                                BranchRepository branches,
                                                NotificationEventPublisher notificationPublisher) {
        this.subscriptions = subscriptions;
        this.userBranches = userBranches;
        this.userRoles = userRoles;
        this.roles = roles;
        this.authorization = authorization;
        this.onboardings = onboardings;
        this.plans = plans;
        this.branches = branches;
        this.notificationPublisher = notificationPublisher;
    }

    /** Activates only explicitly tagged Super Admin hospital-provisioning subscriptions. */
    @Transactional
    public void activateProvisionedSubscriptionsForFirstAdminLogin(UUID userId, UUID organizationId) {
        if (userId == null || organizationId == null) return;
        Set<UUID> branchIds = adminBranchIds(userId, organizationId);
        // A login without exactly one branch scope cannot safely start a single branch's period.
        if (branchIds.size() != 1) return;

        for (Subscription candidate : subscriptions.findByOrganizationIdOrderByCreatedAtDesc(organizationId)) {
            if (!"HOSPITAL_PROVISIONING_ADMIN_LOGIN".equals(candidate.getActivationWorkflow())
                    || !"PENDING".equals(candidate.getStatus())) continue;
            boolean assignedToAdmin = candidate.getBranchId() == null
                    ? branchIds.size() == 1
                    : branchIds.contains(candidate.getBranchId());
            if (!assignedToAdmin) continue;

            Subscription locked = subscriptions.findForUpdate(candidate.getId()).orElse(null);
            if (locked == null || !"HOSPITAL_PROVISIONING_ADMIN_LOGIN".equals(locked.getActivationWorkflow())
                    || !"PENDING".equals(locked.getStatus()) || locked.getCurrentPeriodStart() != null) continue;
            BranchOnboarding onboarding = onboardings.findBySubscriptionId(locked.getId()).orElse(null);
            if (onboarding != null && (onboarding.getInvitationId() == null
                    || !List.of(BranchOnboarding.STATUS_INVITED, BranchOnboarding.STATUS_ACCEPTED)
                    .contains(onboarding.getStatus())
                    || "INCOMPLETE".equals(onboarding.getOnboardingStatus()))) continue;

            Instant startedAt = Instant.now();
            Plan plan = plans.findById(locked.getPlanId()).orElse(null);
            ZonedDateTime end = startedAt.atZone(java.time.ZoneOffset.UTC);
            String cycle = plan == null || plan.getBillingCycle() == null ? "MONTHLY" : plan.getBillingCycle().toUpperCase();
            if (cycle.contains("YEAR") || cycle.contains("ANNUAL")) end = end.plusYears(1);
            else if (cycle.contains("QUARTER")) end = end.plusMonths(3);
            else if (cycle.contains("WEEK")) end = end.plusWeeks(1);
            else if (cycle.contains("DAY")) end = end.plusDays(1);
            else end = end.plusMonths(1);

            locked.setStatus("ACTIVE");
            locked.setStartAt(startedAt);
            locked.setCurrentPeriodStart(startedAt);
            locked.setCurrentPeriodEnd(end.toInstant());
            locked.setUpdatedAt(startedAt);
            subscriptions.save(locked);
            if (onboarding != null) {
                branches.findById(onboarding.getBranchId()).ifPresent(branch -> {
                    branch.setStatus("ACTIVE");
                    branches.save(branch);
                });
                onboarding.setStatus(BranchOnboarding.STATUS_ACTIVATED);
                onboarding.setActivatedAt(startedAt);
                onboarding.setOnboardingStatus("COMPLETED");
                onboarding.setUpdatedAt(startedAt);
                onboardings.save(onboarding);
                publishSubscriptionStarted(onboarding, startedAt);
            }
        }
    }

    /** Records one idempotent activation request for each pending subscription assigned to this admin. */
    @Transactional
    public void requestForHospitalAdminLogin(UUID userId, UUID organizationId) {
        if (userId == null || organizationId == null) return;
        Set<UUID> branchIds = adminBranchIds(userId, organizationId);
        if (branchIds.isEmpty()) return;

        Instant now = Instant.now();
        for (UUID branchId : branchIds) {
            for (Subscription subscription : subscriptions.findByOrganizationIdOrderByCreatedAtDesc(organizationId)) {
                if (!branchId.equals(subscription.getBranchId()) || !"ACTIVE_PENDING_START".equals(subscription.getStatus())) continue;
                Subscription locked = subscriptions.findForUpdate(subscription.getId()).orElse(null);
                if (locked == null || !"ACTIVE_PENDING_START".equals(locked.getStatus()) || locked.getCurrentPeriodStart() != null) continue;
                BranchOnboarding onboarding = onboardings.findBySubscriptionId(locked.getId()).orElse(null);
                if (onboarding == null || onboarding.getPaymentVerifiedAt() == null
                        || onboarding.getInvitationId() == null || "INCOMPLETE".equals(onboarding.getOnboardingStatus())) continue;
                Instant startedAt = Instant.now();
                Plan plan = plans.findById(locked.getPlanId()).orElse(null);
                ZonedDateTime end = startedAt.atZone(java.time.ZoneOffset.UTC);
                String cycle = plan == null || plan.getBillingCycle() == null ? "MONTHLY" : plan.getBillingCycle().toUpperCase();
                if (cycle.contains("YEAR") || cycle.contains("ANNUAL")) end = end.plusYears(1);
                else if (cycle.contains("QUARTER")) end = end.plusMonths(3);
                else if (cycle.contains("WEEK")) end = end.plusWeeks(1);
                else if (cycle.contains("DAY")) end = end.plusDays(1);
                else end = end.plusMonths(1);
                locked.setStatus("ACTIVE");
                locked.setStartAt(startedAt);
                locked.setCurrentPeriodStart(startedAt);
                locked.setCurrentPeriodEnd(end.toInstant());
                locked.setUpdatedAt(startedAt);
                subscriptions.save(locked);
                onboarding.setStatus(BranchOnboarding.STATUS_ACTIVATED);
                onboarding.setActivatedAt(startedAt);
                onboarding.setOnboardingStatus("COMPLETED");
                onboarding.setUpdatedAt(startedAt);
                onboardings.save(onboarding);
                publishSubscriptionStarted(onboarding, startedAt);
            }
        }
        for (Subscription subscription : subscriptions.findByOrganizationIdOrderByCreatedAtDesc(organizationId)) {
            boolean assigned = subscription.getBranchId() == null || branchIds.contains(subscription.getBranchId());
            if (!assigned || !"PENDING".equals(subscription.getStatus())
                    || subscription.getActivationRequestedAt() != null) continue;
            subscription.setActivationRequestedAt(now);
            subscription.setActivationRequestedBy(userId);
            subscription.setUpdatedAt(now);
            subscriptions.save(subscription);
        }
    }

    private void publishSubscriptionStarted(BranchOnboarding onboarding, Instant startedAt) {
        if (onboarding.getCreatedBy() == null) return;
        String branchName = branches.findById(onboarding.getBranchId())
                .map(branch -> branch.getName())
                .filter(name -> name != null && !name.isBlank())
                .orElse("your branch");
        notificationPublisher.publish(new NotificationEvent(
                onboarding.getOrganizationId(), onboarding.getBranchId(), onboarding.getCreatedBy(), null,
                "BRANCH_SUBSCRIPTION_STARTED", "IN_APP", null, null, java.util.Map.of(),
                "Subscription started", "The Hospital Admin signed in for the first time. The subscription for "
                + branchName + " has started.", startedAt));
    }

    @Transactional
    public HospitalAdminSubscriptionAccessResponse currentAdminAccess() {
        authorization.requireRole("HOSPITAL_ADMIN");
        UUID organizationId = authorization.requireOrganizationId();
        UUID userId = authorization.currentUserId();
        requestForHospitalAdminLogin(userId, organizationId);
        Set<UUID> branchIds = adminBranchIds(userId, organizationId);
        List<Subscription> subscriptionsForOrganization = subscriptions
                .findByOrganizationIdOrderByCreatedAtDesc(organizationId);
        List<Subscription> relevant = subscriptionsForOrganization.stream()
                .filter(subscription -> subscription.getBranchId() == null
                        || branchIds.contains(subscription.getBranchId()))
                .toList();
        boolean activated = !branchIds.isEmpty() && branchIds.stream().allMatch(branchId ->
                relevant.stream().anyMatch(subscription ->
                        (subscription.getBranchId() == null || branchId.equals(subscription.getBranchId()))
                                && "ACTIVE".equals(subscription.getStatus())));
        Instant requestedAt = relevant.stream()
                .filter(subscription -> "PENDING".equals(subscription.getStatus()))
                .map(Subscription::getActivationRequestedAt)
                .filter(value -> value != null)
                .max(Instant::compareTo)
                .orElse(null);
        String status = activated ? "ACTIVE" : requestedAt != null ? "REQUESTED" : "PENDING";
        return new HospitalAdminSubscriptionAccessResponse(activated, status, requestedAt);
    }

    private Set<UUID> adminBranchIds(UUID userId, UUID organizationId) {
        Set<UUID> branchIds = userBranches.findByUserIdAndStatus(userId, "ACTIVE").stream()
                .filter(branch -> organizationId.equals(branch.getOrganizationId()))
                .map(UserBranch::getBranchId)
                .collect(Collectors.toSet());
        roles.findFirstByOrganizationIdAndCode(organizationId, "HOSPITAL_ADMIN")
                .ifPresent(role -> userRoles.findByUserIdAndStatus(userId, "ACTIVE").stream()
                        .filter(userRole -> role.getId().equals(userRole.getRoleId()))
                        .filter(userRole -> userRole.getOrganizationId() == null
                                || organizationId.equals(userRole.getOrganizationId()))
                        .map(UserRole::getBranchId)
                        .filter(branchId -> branchId != null)
                        .forEach(branchIds::add));
        return branchIds;
    }
}

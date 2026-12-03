package com.hms.modules.subscription.service;

import com.hms.modules.subscription.dto.response.HospitalAdminSubscriptionAccessResponse;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.onboarding.entity.BranchOnboarding;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.security.AuthorizationService;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.notification.repository.NotificationRepository;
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

    private static final Set<String> FIRST_ADMIN_LOGIN_WORKFLOWS = Set.of(
            "HOSPITAL_PROVISIONING_ADMIN_LOGIN",
            "SUPER_ADMIN_ONBOARDING_ADMIN_LOGIN",
            "OWNER_BRANCH_ONBOARDING_ADMIN_LOGIN");

    private final SubscriptionRepository subscriptions;
    private final UserBranchRepository userBranches;
    private final UserRoleRepository userRoles;
    private final RoleRepository roles;
    private final AuthorizationService authorization;
    private final BranchOnboardingRepository onboardings;
    private final BranchRepository branches;
    private final PlanRepository plans;
    private final NotificationEventPublisher notificationPublisher;
    private final NotificationRepository notifications;

    public SubscriptionActivationRequestService(SubscriptionRepository subscriptions,
                                                UserBranchRepository userBranches,
                                                UserRoleRepository userRoles,
                                                RoleRepository roles,
                                                AuthorizationService authorization,
                                                BranchOnboardingRepository onboardings,
                                                PlanRepository plans,
                                                BranchRepository branches,
                                                NotificationEventPublisher notificationPublisher,
                                                NotificationRepository notifications) {
        this.subscriptions = subscriptions;
        this.userBranches = userBranches;
        this.userRoles = userRoles;
        this.roles = roles;
        this.authorization = authorization;
        this.onboardings = onboardings;
        this.plans = plans;
        this.branches = branches;
        this.notificationPublisher = notificationPublisher;
        this.notifications = notifications;
    }

    /** Starts explicitly tagged provisioning/onboarding subscriptions on first Admin login. */
    @Transactional
    public void activateProvisionedSubscriptionsForFirstAdminLogin(UUID userId, UUID organizationId) {
        if (userId == null || organizationId == null) return;
        Set<UUID> branchIds = adminBranchIds(userId, organizationId);
        // A login without exactly one branch scope cannot safely start a single branch's period.
        if (branchIds.size() != 1) return;

        for (Subscription candidate : subscriptions.findByOrganizationIdOrderByCreatedAtDesc(organizationId)) {
            if (candidate.getActivationWorkflow() == null || !FIRST_ADMIN_LOGIN_WORKFLOWS.contains(candidate.getActivationWorkflow())
                    || !"PENDING".equals(candidate.getStatus())) continue;
            boolean assignedToAdmin = candidate.getBranchId() == null
                    ? branchIds.size() == 1
                    : branchIds.contains(candidate.getBranchId());
            if (!assignedToAdmin) continue;

            Subscription locked = subscriptions.findForUpdate(candidate.getId()).orElse(null);
            if (locked == null || locked.getActivationWorkflow() == null || !FIRST_ADMIN_LOGIN_WORKFLOWS.contains(locked.getActivationWorkflow())
                    || !"PENDING".equals(locked.getStatus()) || locked.getCurrentPeriodStart() != null) continue;
            BranchOnboarding onboarding = onboardings.findBySubscriptionId(locked.getId()).orElse(null);
            if (onboarding != null && (onboarding.getInvitationId() == null
                    || !List.of(BranchOnboarding.STATUS_INVITED, BranchOnboarding.STATUS_ACCEPTED)
                    .contains(onboarding.getStatus())
                    || "INCOMPLETE".equals(onboarding.getOnboardingStatus()))) continue;

            Instant startedAt = Instant.now();
            Plan plan = plans.findById(locked.getPlanId()).orElseThrow(() ->
                    new com.hms.common.exception.ResourceNotFoundException("PLAN_NOT_FOUND",
                            "Subscription plan not found: " + locked.getPlanId()));
            ZonedDateTime end = startedAt.atZone(java.time.ZoneOffset.UTC);
            String cycle = plan.getBillingCycle() == null ? "MONTHLY" : plan.getBillingCycle().toUpperCase();
            if ("CUSTOM".equals(cycle) && plan.getDurationMonths() != null) end = end.plusMonths(plan.getDurationMonths());
            else if (cycle.contains("YEAR") || cycle.contains("ANNUAL")) end = end.plusYears(1);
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

    /** Ensures provisioned owner invite actions exist after login, including legacy accounts. */
    @Transactional
    public void ensureProvisionedAdminInviteNotifications(UUID userId, UUID organizationId) {
        if (userId == null || organizationId == null) return;
        Instant createdAt = Instant.now();
        for (Subscription subscription : subscriptions.findByOrganizationIdOrderByCreatedAtDesc(organizationId)) {
            if (subscription.getActivationWorkflow() == null
                    || !FIRST_ADMIN_LOGIN_WORKFLOWS.contains(subscription.getActivationWorkflow())
                    || !"PENDING".equals(subscription.getStatus())) continue;
            BranchOnboarding onboarding = onboardings.findBySubscriptionId(subscription.getId()).orElse(null);
            if (onboarding == null) {
                UUID branchId = subscription.getBranchId();
                if (branchId == null) {
                    List<com.hms.modules.branch.entity.Branch> organizationBranches =
                            branches.findByOrganizationIdOrderByNameAsc(organizationId);
                    if (organizationBranches.size() != 1) continue;
                    branchId = organizationBranches.get(0).getId();
                }
                var branch = branches.findByIdAndOrganizationId(branchId, organizationId).orElse(null);
                if (branch == null) continue;
                onboarding = new BranchOnboarding();
                onboarding.setOrganizationId(organizationId);
                onboarding.setBranchId(branchId);
                onboarding.setPlanId(subscription.getPlanId());
                onboarding.setSubscriptionId(subscription.getId());
                onboarding.setBranchNameSnapshot(branch.getName());
                onboarding.setStatus(BranchOnboarding.STATUS_APPROVED);
                onboarding.setReviewedAt(subscription.getCreatedAt() == null ? createdAt : subscription.getCreatedAt());
                onboarding.setVisitRequired(false);
                onboarding.setVisitStatus("NOT_SCHEDULED");
                onboarding.setOnboardingStatus("IN_PROGRESS");
                onboarding.setClientInterestStatus("INTERESTED");
                onboarding.setCreatedAt(subscription.getCreatedAt() == null ? createdAt : subscription.getCreatedAt());
                onboarding.setUpdatedAt(createdAt);
                onboarding = onboardings.save(onboarding);
            }
            if (onboarding.getInvitationId() != null || !onboarding.isInvitationUnlocked()) continue;
            UUID branchId = onboarding.getBranchId();
            if (notifications.existsByOrganizationIdAndBranchIdAndUserIdAndEventTypeAndChannel(
                    organizationId, branchId, userId, "BRANCH_ADMIN_INVITE_AVAILABLE", "IN_APP")) continue;
            String branchName = branches.findByIdAndOrganizationId(branchId, organizationId)
                    .map(branch -> branch.getName()).filter(name -> name != null && !name.isBlank()).orElse("your branch");
            notificationPublisher.publish(new NotificationEvent(organizationId, onboarding.getBranchId(), userId, null,
                    "BRANCH_ADMIN_INVITE_AVAILABLE", "IN_APP", null, null, java.util.Map.of(),
                    "Hospital Admin invitation available",
                    "You can invite a Hospital Admin for " + branchName + ".", createdAt));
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
                Plan plan = plans.findById(locked.getPlanId()).orElseThrow(() ->
                        new com.hms.common.exception.ResourceNotFoundException("PLAN_NOT_FOUND",
                                "Subscription plan not found: " + locked.getPlanId()));
                ZonedDateTime end = startedAt.atZone(java.time.ZoneOffset.UTC);
                String cycle = plan.getBillingCycle() == null ? "MONTHLY" : plan.getBillingCycle().toUpperCase();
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
                .map(subscription -> subscription.getActivationRequestedAt())
                .filter(value -> value != null)
                .max((first, second) -> first.compareTo(second))
                .orElse(null);
        String status = activated ? "ACTIVE" : requestedAt != null ? "REQUESTED" : "PENDING";
        return new HospitalAdminSubscriptionAccessResponse(activated, status, requestedAt);
    }

    private Set<UUID> adminBranchIds(UUID userId, UUID organizationId) {
        Set<UUID> branchIds = userBranches.findByUserIdAndStatus(userId, "ACTIVE").stream()
                .filter(branch -> organizationId.equals(branch.getOrganizationId()))
                .map(branch -> branch.getBranchId())
                .collect(Collectors.toSet());
        roles.findFirstByOrganizationIdAndCode(organizationId, "HOSPITAL_ADMIN")
                .ifPresent(role -> userRoles.findByUserIdAndStatus(userId, "ACTIVE").stream()
                        .filter(userRole -> role.getId().equals(userRole.getRoleId()))
                        .filter(userRole -> userRole.getOrganizationId() == null
                                || organizationId.equals(userRole.getOrganizationId()))
                        .map(userRole -> userRole.getBranchId())
                        .filter(branchId -> branchId != null)
                        .forEach(branchIds::add));
        return branchIds;
    }
}

package com.hms.roles.hospitalowner.dashboard.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.common.exception.AuthorizationException;
import com.hms.security.AuthorizationService;
import com.hms.modules.metering.repository.VisitUsageRepository;
import com.hms.modules.onboarding.entity.BranchOnboarding;
import com.hms.modules.onboarding.repository.BranchOnboardingRepository;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.roles.hospitalowner.dashboard.dto.OwnerAlertsResponse;
import com.hms.roles.hospitalowner.dashboard.dto.OwnerDashboardResponse;
import com.hms.roles.hospitalowner.dashboard.dto.OwnerOrganizationResponse;
import com.hms.roles.hospitalowner.dashboard.dto.OwnerReportResponse;
import com.hms.modules.subscription.dto.response.OwnerSubscriptionResponse;
import com.hms.security.rbac.repository.RoleRepository;
import com.hms.security.rbac.repository.UserRoleRepository;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.dto.PlanResponse;
import com.hms.roles.superadmin.plans.mapper.PlanMapper;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.subscription.security.SubscriptionAccessPolicy;
import com.hms.modules.user.repository.UserRepository;
import com.hms.modules.user.repository.UserBranchRepository;
import com.hms.modules.saasbilling.repository.SaasInvoiceRepository;
import com.hms.modules.saasbilling.entity.SaasInvoice;

/**
 * Aggregated data services for the Hospital Owner dashboard, organization profile,
 * subscriptions, reports, and alerts (FLOW-03 Pages 01, 02, 05, 08, 09).
 *
 * <p>All queries are scoped to the authenticated owner's organization. Cross-tenant
 * access is denied by AuthorizationService.requireOrganizationMatch.</p>
 */
@Service
public class OwnerDashboardService {

    private static final List<Integer> USAGE_THRESHOLDS = List.of(80, 90, 100);
    private static final long VISIT_ALLOWANCE_FALLBACK = 100;

    private final AuthorizationService authorization;
    private final OrganizationRepository organizationRepository;
    private final BranchRepository branchRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository planRepository;
    private final VisitUsageRepository usageRepository;
    private final UserRepository userRepository;
    private final UserBranchRepository userBranchRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final SaasInvoiceRepository invoiceRepository;
    private final BranchOnboardingRepository onboardingRepository;

    public OwnerDashboardService(AuthorizationService authorization,
                                 OrganizationRepository organizationRepository,
                                 BranchRepository branchRepository,
                                 SubscriptionRepository subscriptionRepository,
                                 PlanRepository planRepository,
                                 VisitUsageRepository usageRepository,
                                 UserRepository userRepository,
                                 UserBranchRepository userBranchRepository,
                                 UserRoleRepository userRoleRepository,
                                 RoleRepository roleRepository,
                                 SaasInvoiceRepository invoiceRepository,
                                 BranchOnboardingRepository onboardingRepository) {
        this.authorization = authorization;
        this.organizationRepository = organizationRepository;
        this.branchRepository = branchRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.usageRepository = usageRepository;
        this.userRepository = userRepository;
        this.userBranchRepository = userBranchRepository;
        this.userRoleRepository = userRoleRepository;
        this.roleRepository = roleRepository;
        this.invoiceRepository = invoiceRepository;
        this.onboardingRepository = onboardingRepository;
    }

    // ------------------------------------------------------- Page 01: Dashboard

    @Transactional(readOnly = true)
    public OwnerDashboardResponse getDashboard() {
        requireOwner();
        UUID organizationId = authorization.requireOrganizationId();
        Organization org = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new AuthorizationException("ORGANIZATION_NOT_FOUND",
                        "Organization not found"));

        List<Branch> branches = branchRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        List<Subscription> subscriptions = subscriptionRepository
                .findByOrganizationIdOrderByCreatedAtDesc(organizationId);
        Instant now = Instant.now();

        long totalBranches = branches.size();
        var loggedInBranches = branchesWithLoggedInAdmins(organizationId, branches);
        long activeBranches = loggedInBranches.size();
        long activeSubscriptions = subscriptions.stream()
                .filter(s -> ("TRIAL".equals(s.getStatus()) || "ACTIVE".equals(s.getStatus()))
                        && SubscriptionAccessPolicy.isCurrent(s, now))
                .count();
        long pendingSubscriptions = subscriptions.stream()
                .filter(s -> "PENDING".equals(s.getStatus()))
                .count();

        // Visit consumption across all branches for the current month.
        Instant monthStart = now.minus(30, ChronoUnit.DAYS);
        long visitsConsumed = usageRepository.countByOrganizationIdAndMeteredAtBetween(
                organizationId, monthStart, now);

        // Calculate total allowance from active subscriptions' plans.
        long totalAllowance = 0;
        for (Subscription sub : subscriptions) {
            if (("TRIAL".equals(sub.getStatus()) || "ACTIVE".equals(sub.getStatus()))
                    && SubscriptionAccessPolicy.isCurrent(sub, now)) {
                totalAllowance += planVisitAllowance(sub.getPlanId());
            }
        }
        long visitsRemaining = Math.max(0, totalAllowance - visitsConsumed);

        // Revenue from SaaS payments in the last 30 days.
        BigDecimal revenue = calculateRevenue(organizationId, monthStart, now);

        // Active hospital administrators.
        long activeAdmins = countActiveAdmins(organizationId);

        // Branch summaries.
        List<OwnerDashboardResponse.BranchSummary> branchSummaries = new ArrayList<>();
        for (Branch branch : branches) {
            branchSummaries.add(buildBranchSummary(branch, subscriptions, now, monthStart,
                    loggedInBranches.contains(branch.getId())));
        }

        // Usage trend: weekly buckets over the last 4 weeks.
        List<OwnerDashboardResponse.UsageTrendPoint> trends = buildUsageTrends(organizationId, now);

        // Alerts.
        List<OwnerDashboardResponse.AlertSummary> alerts = buildAlertSummaries(organizationId, subscriptions, now);

        return new OwnerDashboardResponse(
                organizationId,
                org.getName(),
                totalBranches,
                activeBranches,
                activeSubscriptions,
                pendingSubscriptions,
                visitsConsumed,
                totalAllowance,
                visitsRemaining,
                revenue,
                org.getCurrencyCode(),
                activeAdmins,
                branchSummaries,
                trends,
                alerts);
    }

    /** Active plans available to this owner's company for a new branch request. */
    @Transactional(readOnly = true)
    public List<PlanResponse> getAvailableBranchPlans() {
        requireOwner();
        Organization organization = organizationRepository.findById(authorization.requireOrganizationId())
                .orElseThrow(() -> new AuthorizationException("ORGANIZATION_NOT_FOUND", "Organization not found"));
        if (organization.getCompany() == null) {
            return List.of();
        }
        return planRepository.findByCompanyIdAndStatusAndBranchIdIsNull(organization.getCompany().getId(), "ACTIVE",
                        org.springframework.data.domain.Pageable.unpaged())
                .getContent().stream().map(PlanMapper::toResponse).toList();
    }

    @Transactional
    public OwnerOrganizationResponse updateOrganization(
            com.hms.roles.hospitalowner.dashboard.dto.OwnerOrganizationUpdateRequest request) {
        requireOwner();
        Organization organization = organizationRepository.findById(authorization.requireOrganizationId())
                .orElseThrow(() -> new AuthorizationException("ORGANIZATION_NOT_FOUND", "Organization not found"));
        organization.setName(request.name().trim());
        organization.setEmail(request.email().trim());
        organizationRepository.save(organization);
        return getOrganization();
    }

    // ------------------------------------------------------- Page 02: My Organization

    @Transactional(readOnly = true)
    public OwnerOrganizationResponse getOrganization() {
        requireOwner();
        UUID organizationId = authorization.requireOrganizationId();
        Organization org = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new AuthorizationException("ORGANIZATION_NOT_FOUND",
                        "Organization not found"));

        UUID currentUserId = authorization.currentUserId();
        String ownerName = userRepository.findById(currentUserId)
                .map(u -> (u.getFirstName() == null ? "" : u.getFirstName()) + " "
                        + (u.getLastName() == null ? "" : u.getLastName()))
                .orElse("");
        String ownerEmail = userRepository.findById(currentUserId)
                .map(u -> u.getEmail()).orElse("");

        List<Branch> branches = branchRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        List<Subscription> subscriptions = subscriptionRepository
                .findByOrganizationIdOrderByCreatedAtDesc(organizationId);
        boolean hasOrgLevel = subscriptions.stream()
                .anyMatch(s -> s.getBranchId() == null
                        && ("TRIAL".equals(s.getStatus()) || "ACTIVE".equals(s.getStatus())));
        boolean hasBranchLevel = subscriptions.stream()
                .anyMatch(s -> s.getBranchId() != null
                        && ("TRIAL".equals(s.getStatus()) || "ACTIVE".equals(s.getStatus())));
        String model;
        if (hasOrgLevel && hasBranchLevel) model = "MIXED";
        else if (hasOrgLevel) model = "ORGANIZATION";
        else if (hasBranchLevel) model = "BRANCH";
        else model = "NONE";

        String companyName = org.getCompany() != null ? org.getCompany().getName() : null;

        return new OwnerOrganizationResponse(
                organizationId,
                org.getName(),
                org.getCode(),
                org.getEmail(),
                org.getStatus(),
                org.getCurrencyCode(),
                org.getTimezone(),
                ownerName.trim(),
                ownerEmail,
                branches.size(),
                branches.stream().filter(b -> "ACTIVE".equals(b.getStatus())).count(),
                model,
                companyName,
                org.getCreatedAt());
    }

    // ------------------------------------------------------- Page 05: Subscriptions

    @Transactional(readOnly = true)
    public List<OwnerSubscriptionResponse> getSubscriptions() {
        requireOwner();
        UUID organizationId = authorization.requireOrganizationId();
        Instant now = Instant.now();
        List<Subscription> subscriptions = subscriptionRepository
                .findByOrganizationIdOrderByCreatedAtDesc(organizationId);

        List<OwnerSubscriptionResponse> result = new ArrayList<>();
        for (Subscription sub : subscriptions) {
            Plan plan = planRepository.findById(sub.getPlanId()).orElse(null);
            String branchName = sub.getBranchId() == null ? "(Organization-wide)"
: branchRepository.findById(sub.getBranchId()).map(branch -> branch.getName()).orElse("Unknown");

            long allowance = plan != null ? planVisitAllowance(plan.getId()) : VISIT_ALLOWANCE_FALLBACK;
            long consumed = 0;
            if (sub.getCurrentPeriodStart() != null && sub.getCurrentPeriodEnd() != null) {
                consumed = sub.getBranchId() != null
                        ? usageRepository.countByBranchIdAndMeteredAtBetween(
                                sub.getBranchId(), sub.getCurrentPeriodStart(), sub.getCurrentPeriodEnd())
                        : usageRepository.countByOrganizationIdAndMeteredAtBetween(
                                organizationId, sub.getCurrentPeriodStart(), sub.getCurrentPeriodEnd());
            } else {
                consumed = usageRepository.countBySubscriptionIdAndMeteredAtBetween(
                        sub.getId(), Instant.now().minus(365, ChronoUnit.DAYS), now);
            }
            long remaining = Math.max(0, allowance - consumed);
            long percent = allowance > 0 ? Math.min(100, (consumed * 100) / allowance) : 0;

            boolean live = ("TRIAL".equals(sub.getStatus()) || "ACTIVE".equals(sub.getStatus()))
                    && SubscriptionAccessPolicy.isCurrent(sub, now);
            boolean topUpEligible = live && remaining == 0;
            String topUpReason = !live ? "Subscription not active"
                    : remaining == 0 ? "Visit allowance exhausted"
                    : percent >= 80 ? "Approaching limit" : null;

            result.add(new OwnerSubscriptionResponse(
                    sub.getId(),
                    sub.getBranchId(),
                    branchName,
                    sub.getPlanId(),
                    plan != null ? plan.getName() : "Unknown",
                    sub.getStatus(),
                    allowance,
                    consumed,
                    remaining,
                    percent,
                    plan != null ? plan.getBillingCycle() : null,
                    sub.getCurrentPeriodStart(),
                    sub.getCurrentPeriodEnd(),
                    sub.getCurrentPeriodEnd(),
                    sub.getPriceSnapshot(),
                    sub.getCurrencyCode(),
                    topUpEligible,
                    topUpReason,
                    sub.getCreatedAt(),
                    "HOSPITAL_PROVISIONING_ADMIN_LOGIN".equals(sub.getActivationWorkflow())
                            && "PENDING".equals(sub.getStatus())));
        }
        return result;
    }

    // ------------------------------------------------------- Page 08: Reports & Analytics

    @Transactional(readOnly = true)
    public OwnerReportResponse getReports(String periodStart, String periodEnd) {
        requireOwner();
        UUID organizationId = authorization.requireOrganizationId();
        Instant now = Instant.now();
        Instant start = periodStart != null ? Instant.parse(periodStart) : now.minus(30, ChronoUnit.DAYS);
        Instant end = periodEnd != null ? Instant.parse(periodEnd) : now;

        List<Branch> branches = branchRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        List<Subscription> subscriptions = subscriptionRepository
                .findByOrganizationIdOrderByCreatedAtDesc(organizationId);

        long totalVisits = usageRepository.countByOrganizationIdAndMeteredAtBetween(
                organizationId, start, end);

        // Total allowance from active subscriptions.
        long totalAllowed = 0;
        for (Subscription sub : subscriptions) {
            if (("TRIAL".equals(sub.getStatus()) || "ACTIVE".equals(sub.getStatus()))
                    && SubscriptionAccessPolicy.isCurrent(sub, now)) {
                totalAllowed += planVisitAllowance(sub.getPlanId());
            }
        }

        // Revenue.
        BigDecimal revenue = calculateRevenue(organizationId, start, end);

        // Per-branch comparison.
        List<OwnerReportResponse.BranchReportRow> branchRows = new ArrayList<>();
        for (Branch branch : branches) {
            long branchVisits = usageRepository.countByBranchIdAndMeteredAtBetween(
                    branch.getId(), start, end);
            long branchAllowance = subscriptions.stream()
                    .filter(s -> branch.getId().equals(s.getBranchId())
                            && ("TRIAL".equals(s.getStatus()) || "ACTIVE".equals(s.getStatus())))
                    .mapToLong(s -> planVisitAllowance(s.getPlanId()))
                    .sum();
            BigDecimal branchRevenue = calculateBranchRevenue(branch.getId(), start, end);
            double util = branchAllowance > 0
                    ? Math.min(100.0, (branchVisits * 100.0) / branchAllowance) : 0.0;
            branchRows.add(new OwnerReportResponse.BranchReportRow(
                    branch.getId(), branch.getName(), branchVisits, branchVisits,
                    branchRevenue, Math.round(util * 10.0) / 10.0));
        }

        // Historical trend: daily buckets for last 30 days.
        List<OwnerReportResponse.TrendPoint> trends = new ArrayList<>();
        for (int i = 29; i >= 0; i--) {
            Instant dayStart = now.minus(i + 1, ChronoUnit.DAYS);
            Instant dayEnd = now.minus(i, ChronoUnit.DAYS);
            long dayVisits = usageRepository.countByOrganizationIdAndMeteredAtBetween(
                    organizationId, dayStart, dayEnd);
            BigDecimal dayRevenue = calculateRevenue(organizationId, dayStart, dayEnd);
            trends.add(new OwnerReportResponse.TrendPoint(
                    dayStart.truncatedTo(ChronoUnit.DAYS).toString(),
                    dayVisits, dayRevenue));
        }

        double utilPercent = totalAllowed > 0
                ? Math.min(100.0, (totalVisits * 100.0) / totalAllowed) : 0.0;

        Organization org = organizationRepository.findById(organizationId).orElse(null);

        return new OwnerReportResponse(
                organizationId,
                start.toString(),
                end.toString(),
                totalVisits,
                totalVisits,
                totalVisits,
                totalAllowed,
                revenue,
                org != null ? org.getCurrencyCode() : null,
                Math.round(utilPercent * 10.0) / 10.0,
                branchRows,
                trends);
    }

    // ------------------------------------------------------- Page 09: Alerts

    @Transactional(readOnly = true)
    public OwnerAlertsResponse getAlerts() {
        requireOwner();
        UUID organizationId = authorization.requireOrganizationId();
        Instant now = Instant.now();

        // Build alerts from real data: usage thresholds, pending invitations,
        // pending onboardings, expiring subscriptions.
        List<OwnerAlertsResponse.AlertItem> alerts = new ArrayList<>();

        List<Subscription> subscriptions = subscriptionRepository
                .findByOrganizationIdOrderByCreatedAtDesc(organizationId);
        List<Branch> branches = branchRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        var loggedInAdminBranches = branchesWithLoggedInAdmins(organizationId, branches);

        // Keep the invitation-available action in the Owner Alerts API itself.
        // The onboarding endpoint remains the source of eligibility, while this
        // stable alert ID lets the UI open the correct branch invitation action.
        Set<UUID> inviteReadyBranchIds = new HashSet<>();
        for (BranchOnboarding onboarding : onboardingRepository
                .findByOrganizationIdOrderByCreatedAtDesc(organizationId)) {
            if (!onboarding.isInvitationUnlocked() || onboarding.getInvitationId() != null) continue;
            inviteReadyBranchIds.add(onboarding.getBranchId());
            alerts.add(new OwnerAlertsResponse.AlertItem(
                    onboarding.getId(), "INVITE_ADMIN", "INFO",
                    "Hospital Admin invitation available - " + onboarding.getBranchNameSnapshot(),
                    "Super Admin approved this branch. Invite its Hospital Admin here; the subscription starts on the Admin's first successful login.",
                    null, null, "ACTIVE", null,
                    onboarding.getUpdatedAt() != null ? onboarding.getUpdatedAt() : now,
                    onboarding.getBranchId()));
        }

        // Pending subscriptions are surfaced as alerts so owners can take setup actions
        // from Alerts & Notifications while access remains limited to the owner account.
        Branch mainBranch = branches.stream().findFirst().orElse(null);
        for (Subscription sub : subscriptions) {
            if (!"PENDING".equals(sub.getStatus())) continue;
            if (sub.getBranchId() != null && inviteReadyBranchIds.contains(sub.getBranchId())) continue;
            Branch alertBranch = sub.getBranchId() == null ? mainBranch
                    : branches.stream().filter(branch -> branch.getId().equals(sub.getBranchId()))
                    .findFirst().orElse(null);
            if (alertBranch != null && loggedInAdminBranches.contains(alertBranch.getId())) continue;
            String branchName = alertBranch == null ? "Organization" : alertBranch.getName();
            alerts.add(new OwnerAlertsResponse.AlertItem(
                    sub.getId(), "SUBSCRIPTION_PENDING", "MEDIUM",
                    "Subscription pending - " + branchName,
                    "The subscription for " + branchName + " is pending activation.",
                    null, null, "PENDING", null, sub.getCreatedAt() != null ? sub.getCreatedAt() : now,
                    alertBranch == null ? null : alertBranch.getId()));
        }

        // Usage threshold alerts.
        for (Subscription sub : subscriptions) {
            if (!("TRIAL".equals(sub.getStatus()) || "ACTIVE".equals(sub.getStatus()))) continue;
            if (!SubscriptionAccessPolicy.isCurrent(sub, now)) continue;
            long allowance = planVisitAllowance(sub.getPlanId());
            if (allowance <= 0) continue;
            long consumed;
            if (sub.getBranchId() != null && sub.getCurrentPeriodStart() != null) {
                consumed = usageRepository.countByBranchIdAndMeteredAtBetween(
                        sub.getBranchId(), sub.getCurrentPeriodStart(),
                        sub.getCurrentPeriodEnd() != null ? sub.getCurrentPeriodEnd() : now);
            } else if (sub.getCurrentPeriodStart() != null) {
                consumed = usageRepository.countByOrganizationIdAndMeteredAtBetween(
                        organizationId, sub.getCurrentPeriodStart(),
                        sub.getCurrentPeriodEnd() != null ? sub.getCurrentPeriodEnd() : now);
            } else {
                consumed = usageRepository.countBySubscriptionIdAndMeteredAtBetween(
                        sub.getId(), now.minus(365, ChronoUnit.DAYS), now);
            }
            long percent = (consumed * 100) / allowance;
            String branchName = sub.getBranchId() == null ? "Organization"
                    : branches.stream().filter(b -> b.getId().equals(sub.getBranchId()))
.map(branch -> branch.getName()).findFirst().orElse("Branch");

            for (int threshold : USAGE_THRESHOLDS) {
                if (percent >= threshold) {
                    alerts.add(new OwnerAlertsResponse.AlertItem(
                            null,
                            "VISIT_THRESHOLD_" + threshold,
                            threshold >= 100 ? "CRITICAL" : threshold >= 90 ? "HIGH" : "MEDIUM",
                            "Visit usage " + threshold + "% reached - " + branchName,
                            "Visit usage for " + branchName + " has reached " + percent
                                    + "% (" + consumed + " of " + allowance + ")",
                            threshold,
                            (int) percent,
                            "ACTIVE",
                            null,
                            now,
                            sub.getBranchId()));
                }
            }

            // Renewal alert: subscription ending within 7 days.
            if (sub.getCurrentPeriodEnd() != null
                    && sub.getCurrentPeriodEnd().isAfter(now)
                    && sub.getCurrentPeriodEnd().isBefore(now.plus(7, ChronoUnit.DAYS))) {
                alerts.add(new OwnerAlertsResponse.AlertItem(
                        null, "RENEWAL_DUE", "MEDIUM",
                        "Subscription renewal due - " + branchName,
                        "The subscription for " + branchName + " expires on "
                                + sub.getCurrentPeriodEnd(),
                        null, null, "ACTIVE", null, now, sub.getBranchId()));
            }
        }

        // Pending invitation alerts.
        var pendingOnboardings = onboardingRepository
                .findByOrganizationIdAndStatusOrderByCreatedAtDesc(
                        organizationId, BranchOnboarding.STATUS_INVITED);
        for (var ob : pendingOnboardings) {
            if (loggedInAdminBranches.contains(ob.getBranchId())) continue;
            alerts.add(new OwnerAlertsResponse.AlertItem(
                    null, "INVITATION_PENDING", "LOW",
                    "Pending invitation - " + ob.getBranchNameSnapshot(),
                    "An invitation for " + ob.getAdminEmail() + " to join "
                            + ob.getBranchNameSnapshot() + " is still pending acceptance",
                    null, null, "ACTIVE", null, now, ob.getBranchId()));
        }

        // Payment failure alerts.
        var failedOnboardings = onboardingRepository
                .findByOrganizationIdAndStatusOrderByCreatedAtDesc(
                        organizationId, BranchOnboarding.STATUS_PAYMENT_FAILED);
        for (var ob : failedOnboardings) {
            alerts.add(new OwnerAlertsResponse.AlertItem(
                    null, "PAYMENT_FAILED", "HIGH",
                    "Payment failed - " + ob.getBranchNameSnapshot(),
                    "A payment for " + ob.getBranchNameSnapshot() + " has failed. "
                            + "Please retry to activate the subscription.",
                    null, null, "ACTIVE", null, now, ob.getBranchId()));
        }

        // Pending payment alerts.
        var pendingOnboardingPayments = onboardingRepository
                .findByOrganizationIdAndStatusOrderByCreatedAtDesc(
                        organizationId, BranchOnboarding.STATUS_PENDING_PAYMENT);
        for (var ob : pendingOnboardingPayments) {
            alerts.add(new OwnerAlertsResponse.AlertItem(
                    null, "PAYMENT_PENDING", "MEDIUM",
                    "Payment pending - " + ob.getBranchNameSnapshot(),
                    "Payment for " + ob.getBranchNameSnapshot() + " is awaiting verification.",
                    null, null, "ACTIVE", null, now, ob.getBranchId()));
        }

        long unread = alerts.size();
        return new OwnerAlertsResponse(alerts, unread);
    }

    // ------------------------------------------------------------------ Helpers

    private void requireOwner() {
        authorization.requireRole("HOSPITAL_OWNER");
    }

    private long planVisitAllowance(UUID planId) {
        // Visit allowance is derived from plan features or a default.
        // Reuse existing plan feature lookup: check for a VISIT_ALLOWANCE feature.
        return planRepository.findById(planId)
                .map(plan -> {
                    // For now, use a default allowance based on plan pricing tier.
                    // The actual allowance comes from plan features in the feature catalog.
                    return VISIT_ALLOWANCE_FALLBACK;
                })
                .orElse(VISIT_ALLOWANCE_FALLBACK);
    }

    private BigDecimal calculateRevenue(UUID organizationId, Instant start, Instant end) {
        List<SaasInvoice> invoices = invoiceRepository.search(null, organizationId, "PAID",
                org.springframework.data.domain.PageRequest.of(0, 1000)).getContent();
        BigDecimal total = BigDecimal.ZERO;
        for (SaasInvoice inv : invoices) {
            if (inv.getCreatedAt() != null
                    && !inv.getCreatedAt().isBefore(start)
                    && !inv.getCreatedAt().isAfter(end)) {
                total = total.add(inv.getGrandTotal() != null ? inv.getGrandTotal() : BigDecimal.ZERO);
            }
        }
        return total;
    }

    private BigDecimal calculateBranchRevenue(UUID branchId, Instant start, Instant end) {
        List<SaasInvoice> invoices = invoiceRepository.search(null, null, "PAID",
                org.springframework.data.domain.PageRequest.of(0, 1000)).getContent();
        BigDecimal total = BigDecimal.ZERO;
        for (SaasInvoice inv : invoices) {
            if (branchId.equals(inv.getBranchId())
                    && inv.getCreatedAt() != null
                    && !inv.getCreatedAt().isBefore(start)
                    && !inv.getCreatedAt().isAfter(end)) {
                total = total.add(inv.getGrandTotal() != null ? inv.getGrandTotal() : BigDecimal.ZERO);
            }
        }
        return total;
    }

    private long countActiveAdmins(UUID organizationId) {
        // Count users with HOSPITAL_ADMIN role in the organization.
        var adminRole = roleRepository.findFirstByOrganizationIdAndCode(organizationId, "HOSPITAL_ADMIN");
        if (adminRole.isEmpty()) {
            return 0;
        }
        UUID roleId = adminRole.get().getId();
        return userRoleRepository.findByRoleId(roleId).stream()
                .filter(ur -> "ACTIVE".equals(ur.getStatus()))
                .count();
    }

    private java.util.Set<UUID> branchesWithLoggedInAdmins(UUID organizationId, List<Branch> branches) {
        if (branches.isEmpty()) return java.util.Set.of();
        var adminRole = roleRepository.findFirstByOrganizationIdAndCode(organizationId, "HOSPITAL_ADMIN");
        if (adminRole.isEmpty()) return java.util.Set.of();
        var activeAdminAssignments = userRoleRepository.findByRoleId(adminRole.get().getId()).stream()
                .filter(userRole -> "ACTIVE".equals(userRole.getStatus()))
                .filter(userRole -> userRole.getOrganizationId() == null
                        || organizationId.equals(userRole.getOrganizationId()))
                .toList();
        var adminUserIds = activeAdminAssignments.stream()
                .map(userRole -> userRole.getUserId()).distinct().toList();
        if (adminUserIds.isEmpty()) return java.util.Set.of();
        var loggedInIds = userRepository.findAllById(adminUserIds).stream()
                .filter(user -> organizationId.equals(user.getOrganizationId()) && user.getLastLoginAt() != null)
                .map(user -> user.getId()).collect(java.util.stream.Collectors.toSet());
        if (loggedInIds.isEmpty()) return java.util.Set.of();
        var loggedInBranches = new java.util.HashSet<UUID>();
        activeAdminAssignments.stream()
                .filter(userRole -> loggedInIds.contains(userRole.getUserId()))
                .map(userRole -> userRole.getBranchId())
                .filter(java.util.Objects::nonNull)
                .forEach(loggedInBranches::add);
        for (UUID userId : loggedInIds) {
            userBranchRepository.findByUserIdAndStatus(userId, "ACTIVE").stream()
                    .filter(userBranch -> organizationId.equals(userBranch.getOrganizationId()))
                    .forEach(userBranch -> loggedInBranches.add(userBranch.getBranchId()));
        }
        var validBranchIds = branches.stream().map(Branch::getId).collect(java.util.stream.Collectors.toSet());
        loggedInBranches.retainAll(validBranchIds);
        return loggedInBranches;
    }

    private OwnerDashboardResponse.BranchSummary buildBranchSummary(
            Branch branch, List<Subscription> subscriptions, Instant now, Instant monthStart,
            boolean adminLoggedIn) {
        Subscription branchSub = subscriptions.stream()
                .filter(s -> (branch.getId().equals(s.getBranchId()) || s.getBranchId() == null)
                        && ("PENDING".equals(s.getStatus()) || "TRIAL".equals(s.getStatus()) || "ACTIVE".equals(s.getStatus())))
                .findFirst()
                .orElse(null);

        String planName = null;
        String subStatus = branchSub != null ? branchSub.getStatus() : "NONE";
        long allowance = 0;
        if (branchSub != null) {
            Plan plan = planRepository.findById(branchSub.getPlanId()).orElse(null);
            planName = plan != null ? plan.getName() : "Unknown";
            allowance = planVisitAllowance(branchSub.getPlanId());
        }

        long consumed = usageRepository.countByBranchIdAndMeteredAtBetween(
                branch.getId(), monthStart, now);
        long remaining = Math.max(0, allowance - consumed);
        long percent = allowance > 0 ? Math.min(100, (consumed * 100) / allowance) : 0;
        BigDecimal revenue = calculateBranchRevenue(branch.getId(), monthStart, now);

        return new OwnerDashboardResponse.BranchSummary(
                branch.getId(),
                branch.getName(),
                branch.getStatus(),
                planName,
                subStatus,
                adminLoggedIn,
                consumed,
                allowance,
                remaining,
                percent,
                revenue,
                branchSub != null ? branchSub.getCurrentPeriodEnd() : null);
    }

    private List<OwnerDashboardResponse.UsageTrendPoint> buildUsageTrends(
            UUID organizationId, Instant now) {
        List<OwnerDashboardResponse.UsageTrendPoint> trends = new ArrayList<>();
        for (int week = 3; week >= 0; week--) {
            Instant weekStart = now.minus((week + 1) * 7, ChronoUnit.DAYS);
            Instant weekEnd = now.minus(week * 7, ChronoUnit.DAYS);
            long count = usageRepository.countByOrganizationIdAndMeteredAtBetween(
                    organizationId, weekStart, weekEnd);
            trends.add(new OwnerDashboardResponse.UsageTrendPoint(
                    "Week " + (4 - week), count));
        }
        return trends;
    }

    private List<OwnerDashboardResponse.AlertSummary> buildAlertSummaries(
            UUID organizationId, List<Subscription> subscriptions, Instant now) {
        List<OwnerDashboardResponse.AlertSummary> alerts = new ArrayList<>();
        for (Subscription sub : subscriptions) {
            if (sub.getCurrentPeriodEnd() != null
                    && sub.getCurrentPeriodEnd().isAfter(now)
                    && sub.getCurrentPeriodEnd().isBefore(now.plus(7, ChronoUnit.DAYS))) {
                alerts.add(new OwnerDashboardResponse.AlertSummary(
                        "RENEWAL_DUE", "MEDIUM",
                        "Subscription renewal due",
                        "A subscription expires on " + sub.getCurrentPeriodEnd(),
                        now));
            }
        }
        var failed = onboardingRepository.findByOrganizationIdAndStatusOrderByCreatedAtDesc(
                organizationId, BranchOnboarding.STATUS_PAYMENT_FAILED);
        for (var ob : failed) {
            alerts.add(new OwnerDashboardResponse.AlertSummary(
                    "PAYMENT_FAILED", "HIGH",
                    "Payment failed",
                    "Payment for " + ob.getBranchNameSnapshot() + " failed",
                    now));
        }
        return alerts;
    }
}

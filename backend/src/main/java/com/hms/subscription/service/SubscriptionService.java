package com.hms.subscription.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.subscription.dto.request.SubscriptionRequest;
import com.hms.subscription.dto.response.SubscriptionResponse;
import com.hms.subscription.entity.Plan;
import com.hms.subscription.entity.Subscription;
import com.hms.subscription.mapper.SubscriptionMapper;
import com.hms.subscription.repository.PlanRepository;
import com.hms.subscription.repository.SubscriptionRepository;
import com.hms.subscription.SubscriptionStateTransitionPolicy;
@Service
public class SubscriptionService {

    private static final String NOT_FOUND_CODE = "SUBSCRIPTION_NOT_FOUND";
    private static final String PLAN_NOT_FOUND_CODE = "PLAN_NOT_FOUND";

    private final SubscriptionRepository repository;
    private final PlanRepository planRepository;
    private final com.hms.organization.repository.OrganizationRepository organizationRepository;
    private final SubscriptionStateTransitionPolicy transitionPolicy;
    private final com.hms.common.security.PlatformAccessService access;
    private final com.hms.audit.service.AuditService audit;

    public SubscriptionService(SubscriptionRepository repository,
                               PlanRepository planRepository,
                               com.hms.organization.repository.OrganizationRepository organizationRepository,
                               SubscriptionStateTransitionPolicy transitionPolicy,
                               com.hms.common.security.PlatformAccessService access, com.hms.audit.service.AuditService audit) {
        this.repository = repository;
        this.planRepository = planRepository;
        this.organizationRepository = organizationRepository;
        this.transitionPolicy = transitionPolicy;
        this.access = access; this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<SubscriptionResponse> list(UUID companyId, UUID organizationId, String status, int page, int size) {
        // Platform administrators may read any scope. Hospital-scoped identities (owner or
        // administrator) may read only their own organization's subscriptions.
        UUID callerOrganization = access.currentOrganizationOrNull();
        if (callerOrganization == null) {
            access.requireAdministrator();
            if (organizationId != null) access.requireOrganization(organizationId);
            if (companyId != null) access.requireCompany(companyId);
            else if (organizationId == null) companyId=access.currentCompanyOrAll();
        } else {
            organizationId = callerOrganization;
            companyId = null;
        }
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(Subscription::getCreatedAt)));
        boolean hasStatus = status != null && !status.isBlank();
        Page<Subscription> results;
        if (companyId != null) {
            List<UUID> organizationIds = organizationRepository.findByCompanyIdOrderByNameAsc(companyId).stream()
                    .map(value -> value.getId())
                    .toList();
            results = hasStatus
                    ? repository.findByOrganizationIdInAndStatus(organizationIds, status, pageable)
                    : repository.findByOrganizationIdIn(organizationIds, pageable);
        } else if (organizationId != null) {
            results = hasStatus
                    ? repository.findByOrganizationIdAndStatus(organizationId, status, pageable)
                    : repository.findByOrganizationId(organizationId, pageable);
        } else if (hasStatus) {
            results = repository.findByStatus(status, pageable);
        } else {
            results = repository.findAll(pageable);
        }
        return PageResponse.from(results, SubscriptionMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SubscriptionResponse get(UUID id) {
        return SubscriptionMapper.toResponse(require(id));
    }

    @Transactional
    public SubscriptionResponse create(SubscriptionRequest request) {
        access.requireAdministrator(); access.requireOrganization(request.organizationId());
        // A null branchId creates an organization-wide (single-branch) subscription. A non-null
        // branchId creates a branch-level subscription that must belong to the organization.
        if (request.branchId() != null) access.requireBranch(request.organizationId(), request.branchId());
        Plan plan = planRepository.findById(request.planId()).orElseThrow(() ->
                new ResourceNotFoundException(PLAN_NOT_FOUND_CODE, "Plan not found"));
        access.requirePlanOrganization(plan,request.organizationId());
        if (request.status()!=null && !java.util.Set.of("TRIAL","ACTIVE","PENDING").contains(request.status()))
            throw new com.hms.common.exception.BusinessValidationException("SUBSCRIPTION_STATUS_INVALID","New subscriptions must be trial, active, or pending");
        if (request.currentPeriodEnd()!=null && request.currentPeriodStart()!=null && !request.currentPeriodEnd().isAfter(request.currentPeriodStart()))
            throw new com.hms.common.exception.BusinessValidationException("SUBSCRIPTION_PERIOD_INVALID","Subscription period end must follow its start");

        // Auto-calculate trialEndAt from plan.trialDays if not provided (Section 8)
        Instant trialEndAt = request.trialEndAt();
        if (trialEndAt == null && request.startAt() != null && plan.getTrialDays() != null && plan.getTrialDays() > 0) {
            trialEndAt = request.startAt().plusSeconds(plan.getTrialDays() * 86400L);
        }
        if (trialEndAt == null && plan.getTrialDays() != null && plan.getTrialDays() > 0) {
            trialEndAt = Instant.now().plusSeconds(plan.getTrialDays() * 86400L);
        }

        UUID orgId = request.organizationId();
        UUID branchId = request.branchId();
        var liveStatuses = java.util.Set.of("TRIAL", "ACTIVE");
        boolean duplicate = branchId == null
                ? repository.existsByOrganizationIdAndBranchIdIsNullAndStatusIn(orgId, liveStatuses)
                : repository.existsByOrganizationIdAndBranchIdAndStatusIn(orgId, branchId, liveStatuses);
        if (duplicate) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "SUBSCRIPTION_ALREADY_ACTIVE",
                    branchId == null
                            ? "The organization already has an active or trial organization-level subscription"
                            : "The branch already has an active or trial subscription");
        }

        Subscription subscription = new Subscription();
        subscription.setOrganizationId(orgId);
        subscription.setBranchId(branchId);
        subscription.setPlanId(plan.getId());
        subscription.setStatus(request.status() == null || request.status().isBlank() ? "TRIAL" : request.status());
        subscription.setStartAt(request.startAt() == null ? Instant.now() : request.startAt());
        subscription.setTrialEndAt(trialEndAt);
        subscription.setCurrentPeriodStart(request.currentPeriodStart());
        subscription.setCurrentPeriodEnd(request.currentPeriodEnd());
        subscription.setPriceSnapshot(plan.getPrice());
        subscription.setCurrencyCode(plan.getCurrencyCode());
        Instant now = Instant.now();
        subscription.setCreatedAt(now);
        subscription.setUpdatedAt(now);
        Subscription saved=repository.save(subscription);
        audit.record(com.hms.audit.service.AuditService.AuditEntry.of("SUBSCRIPTION","SUBSCRIPTION_CREATED","Subscription",saved.getId()).withOrganization(saved.getOrganizationId()));
        return SubscriptionMapper.toResponse(saved);
    }

    @Transactional
    public SubscriptionResponse transitionStatus(UUID id, String requestedStatus) {
        access.requireAdministrator();
        Subscription subscription = repository.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE,"Subscription not found"));
        access.requireOrganization(subscription.getOrganizationId());
        transitionPolicy.validate(subscription.getStatus(), requestedStatus);
        subscription.setStatus(requestedStatus);
        Instant now = Instant.now();
        subscription.setUpdatedAt(now);
        audit.record(com.hms.audit.service.AuditService.AuditEntry.of("SUBSCRIPTION","SUBSCRIPTION_STATUS_CHANGED","Subscription",id).withOrganization(subscription.getOrganizationId()));
        switch (requestedStatus) {
            case "CANCELLED" -> {
                if (subscription.getCancelledAt() == null) {
                    subscription.setCancelledAt(now);
                }
            }
            case "EXPIRED" -> {
                if (subscription.getExpiredAt() == null) {
                    subscription.setExpiredAt(now);
                }
            }
            default -> { }
        }
        return SubscriptionMapper.toResponse(repository.save(subscription));
    }

    private Subscription require(UUID id) {
        access.requireAdministrator();
        Subscription subscription=repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Subscription not found"));
        access.requireOrganization(subscription.getOrganizationId()); return subscription;
    }
}

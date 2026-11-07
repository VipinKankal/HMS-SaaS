package com.hms.modules.subscription.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.modules.subscription.dto.request.SubscriptionRequest;
import com.hms.modules.subscription.dto.response.SubscriptionResponse;
import com.hms.modules.subscription.dto.request.SubscriptionPlanChangeRequest;
import com.hms.modules.subscription.dto.request.SubscriptionAddOnRequest;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.addons.entity.AddOn;
import com.hms.roles.superadmin.addons.entity.AddOnAssignment;
import com.hms.modules.subscription.dto.response.SubscriptionAddOnResponse;
import com.hms.modules.subscription.entity.Subscription;
import com.hms.modules.subscription.mapper.SubscriptionMapper;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.modules.subscription.policy.SubscriptionStateTransitionPolicy;
import com.hms.common.code.DisplayCodeService;
@Service
public class SubscriptionService {

    private static final String NOT_FOUND_CODE = "SUBSCRIPTION_NOT_FOUND";
    private static final String PLAN_NOT_FOUND_CODE = "PLAN_NOT_FOUND";

    private final SubscriptionRepository repository;
    private final PlanRepository planRepository;
    private final com.hms.roles.superadmin.addons.repository.AddOnRepository addOnRepository;
    private final com.hms.roles.superadmin.addons.repository.AddOnAssignmentRepository addOnAssignmentRepository;
    private final com.hms.modules.organization.repository.OrganizationRepository organizationRepository;
    private final SubscriptionStateTransitionPolicy transitionPolicy;
    private final com.hms.security.PlatformAccessService access;
    private final com.hms.modules.audit.service.AuditService audit;
    private final DisplayCodeService displayCodes;

    public SubscriptionService(SubscriptionRepository repository,
                               PlanRepository planRepository,
                               com.hms.roles.superadmin.addons.repository.AddOnRepository addOnRepository,
                               com.hms.roles.superadmin.addons.repository.AddOnAssignmentRepository addOnAssignmentRepository,
                               com.hms.modules.organization.repository.OrganizationRepository organizationRepository,
                               SubscriptionStateTransitionPolicy transitionPolicy,
                               com.hms.security.PlatformAccessService access, com.hms.modules.audit.service.AuditService audit, DisplayCodeService displayCodes) {
        this.repository = repository;
        this.planRepository = planRepository;
        this.addOnRepository = addOnRepository;
        this.addOnAssignmentRepository = addOnAssignmentRepository;
        this.organizationRepository = organizationRepository;
        this.transitionPolicy = transitionPolicy;
        this.access = access; this.audit = audit; this.displayCodes = displayCodes;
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
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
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
        Integer trialDays = plan.getTrialDays();
        if (trialEndAt == null && request.startAt() != null && trialDays != null && trialDays > 0) {
            trialEndAt = request.startAt().plusSeconds(trialDays * 86400L);
        }
        if (trialEndAt == null && trialDays != null && trialDays > 0) {
            trialEndAt = Instant.now().plusSeconds(trialDays * 86400L);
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
        subscription.setCode(displayCodes.next("subscription_code_seq", "SUB-"));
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
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry.of("SUBSCRIPTION","SUBSCRIPTION_CREATED","Subscription",saved.getId()).withOrganization(saved.getOrganizationId()));
        return SubscriptionMapper.toResponse(saved);
    }

    /** Creates a pending subscription whose service period begins on the assigned Hospital Admin's first login. */
    @Transactional
    public SubscriptionResponse createForHospitalProvisioning(SubscriptionRequest request) {
        if (request == null || !"PENDING".equals(request.status())) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "PROVISIONED_SUBSCRIPTION_MUST_BE_PENDING",
                    "Hospital provisioning subscriptions must start pending");
        }
        SubscriptionResponse created = create(request);
        Subscription subscription = repository.findForUpdate(created.id()).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Subscription not found"));
        subscription.setActivationWorkflow("HOSPITAL_PROVISIONING_ADMIN_LOGIN");
        subscription.setStartAt(null);
        subscription.setTrialEndAt(null);
        subscription.setCurrentPeriodStart(null);
        subscription.setCurrentPeriodEnd(null);
        subscription.setUpdatedAt(Instant.now());
        return SubscriptionMapper.toResponse(repository.save(subscription));
    }

    @Transactional
    public SubscriptionResponse transitionStatus(UUID id, String requestedStatus) {
        access.requireAdministrator();
        Subscription subscription = repository.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE,"Subscription not found"));
        access.requireOrganization(subscription.getOrganizationId());
        String previousStatus = subscription.getStatus();
        transitionPolicy.validate(subscription.getStatus(), requestedStatus);
        subscription.setStatus(requestedStatus);
        Instant now = Instant.now();
        if (List.of("PENDING", "EXPIRED").contains(previousStatus) && "ACTIVE".equals(requestedStatus)) {
            Plan plan = planRepository.findById(subscription.getPlanId()).orElseThrow(() ->
                    new ResourceNotFoundException(PLAN_NOT_FOUND_CODE, "Plan not found"));
            subscription.setCurrentPeriodStart(now);
            subscription.setCurrentPeriodEnd("YEARLY".equalsIgnoreCase(plan.getBillingCycle())
                    ? now.atZone(ZoneOffset.UTC).plusYears(1).toInstant()
                    : now.atZone(ZoneOffset.UTC).plusMonths(1).toInstant());
        }
        subscription.setUpdatedAt(now);
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry.of("SUBSCRIPTION","SUBSCRIPTION_STATUS_CHANGED","Subscription",id).withOrganization(subscription.getOrganizationId()));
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

    @Transactional
    public SubscriptionResponse changePlan(UUID id, SubscriptionPlanChangeRequest request) {
        access.requireAdministrator();
        Subscription subscription = repository.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Subscription not found"));
        access.requireOrganization(subscription.getOrganizationId());
        if (List.of("CANCELLED", "EXPIRED").contains(subscription.getStatus()))
            throw new com.hms.common.exception.BusinessValidationException("SUBSCRIPTION_TERMINAL", "A terminal subscription cannot change plan");
        Plan plan = planRepository.findById(request.planId()).orElseThrow(() -> new ResourceNotFoundException(PLAN_NOT_FOUND_CODE, "Plan not found"));
        if (!"ACTIVE".equals(plan.getStatus()))
            throw new com.hms.common.exception.BusinessValidationException("PLAN_INACTIVE", "The selected plan is not active");
        UUID previous = subscription.getPlanId();
        subscription.setPlanId(plan.getId());
        subscription.setPriceSnapshot(plan.getPrice());
        subscription.setCurrencyCode(plan.getCurrencyCode());
        subscription.setUpdatedAt(Instant.now());
        Subscription saved = repository.save(subscription);
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry.of("SUBSCRIPTION", "SUBSCRIPTION_PLAN_CHANGED", "Subscription", id)
                .withOrganization(saved.getOrganizationId()).withSnapshot(java.util.Map.of("planId", previous == null ? "" : previous.toString()), java.util.Map.of("planId", plan.getId().toString())));
        return SubscriptionMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SubscriptionAddOnResponse> listAddOns(UUID subscriptionId) {
        Subscription subscription = require(subscriptionId);
        return addOnAssignmentRepository.findBySubscriptionIdOrderByCreatedAtDesc(subscription.getId()).stream()
                .map(assignment -> {
                    AddOn addOn = addOnRepository.findById(assignment.getAddOnId()).orElse(null);
                    return new SubscriptionAddOnResponse(assignment.getId(), assignment.getAddOnId(),
                            addOn == null ? "Removed add-on" : addOn.getName(),
                            addOn == null ? "" : addOn.getCode(), assignment.getStatus(),
                            assignment.getPriceSnapshot(), assignment.getCreatedAt());
                }).toList();
    }

    @Transactional
    public SubscriptionAddOnResponse assignAddOn(UUID subscriptionId, SubscriptionAddOnRequest request) {
        Subscription subscription = require(subscriptionId);
        if (!List.of("TRIAL", "ACTIVE").contains(subscription.getStatus())) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "SUBSCRIPTION_ADD_ON_INACTIVE", "Add-ons can only be assigned to active or trial subscriptions");
        }
        AddOn addOn = addOnRepository.findById(request.addOnId()).orElseThrow(() ->
                new ResourceNotFoundException("ADD_ON_NOT_FOUND", "Add-on not found"));
        if (!"ACTIVE".equals(addOn.getStatus())) {
            throw new com.hms.common.exception.BusinessValidationException("ADD_ON_INACTIVE", "The selected add-on is not active");
        }
        var organization = organizationRepository.findById(subscription.getOrganizationId()).orElseThrow(() ->
                new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found"));
        if (!organization.getCompany().getId().equals(addOn.getCompany().getId())) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "ADD_ON_COMPANY_MISMATCH", "The selected add-on belongs to another company");
        }
        Plan plan = planRepository.findById(subscription.getPlanId()).orElseThrow(() ->
                new ResourceNotFoundException(PLAN_NOT_FOUND_CODE, "Plan not found"));
        if (addOn.getEligiblePlanCodes() != null && !addOn.getEligiblePlanCodes().isEmpty()
                && !addOn.getEligiblePlanCodes().contains(plan.getCode())) {
            throw new com.hms.common.exception.BusinessValidationException(
                    "ADD_ON_PLAN_INELIGIBLE", "The selected add-on is not eligible for this plan");
        }
        if (addOnAssignmentRepository.existsBySubscriptionIdAndAddOnId(subscriptionId, addOn.getId())) {
            throw new com.hms.common.exception.BusinessValidationException("ADD_ON_ALREADY_ASSIGNED", "This add-on is already assigned");
        }
        AddOnAssignment assignment = new AddOnAssignment();
        Instant now = Instant.now();
        assignment.setId(UUID.randomUUID());
        assignment.setSubscriptionId(subscriptionId);
        assignment.setAddOnId(addOn.getId());
        assignment.setStatus("ACTIVE");
        assignment.setPriceSnapshot(addOn.getPrice());
        assignment.setCreatedAt(now);
        assignment.setUpdatedAt(now);
        addOnAssignmentRepository.save(assignment);
        audit.record(com.hms.modules.audit.service.AuditService.AuditEntry.of(
                "SUBSCRIPTION", "SUBSCRIPTION_ADD_ON_ASSIGNED", "Subscription", subscriptionId)
                .withOrganization(subscription.getOrganizationId()));
        return new SubscriptionAddOnResponse(assignment.getId(), addOn.getId(), addOn.getName(), addOn.getCode(),
                assignment.getStatus(), assignment.getPriceSnapshot(), assignment.getCreatedAt());
    }

    private Subscription require(UUID id) {
        access.requireAdministrator();
        Subscription subscription=repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Subscription not found"));
        access.requireOrganization(subscription.getOrganizationId()); return subscription;
    }
}

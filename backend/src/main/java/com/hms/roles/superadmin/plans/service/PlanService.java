package com.hms.roles.superadmin.plans.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.roles.superadmin.plans.dto.PlanRequest;
import com.hms.roles.superadmin.plans.dto.PlanResponse;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.mapper.PlanMapper;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.modules.subscription.repository.SubscriptionRepository;
import com.hms.roles.superadmin.features.repository.FeatureRepository;

@Service
public class PlanService {

    private static final String NOT_FOUND_CODE = "PLAN_NOT_FOUND";
    private final PlanRepository repository;
    private final com.hms.security.PlatformAccessService access;
    private final SubscriptionRepository subscriptionRepository;
    private final FeatureRepository featureRepository;
    private final JdbcTemplate jdbcTemplate;

    public PlanService(PlanRepository repository, com.hms.security.PlatformAccessService access,
            SubscriptionRepository subscriptionRepository, FeatureRepository featureRepository,
            JdbcTemplate jdbcTemplate) {
        this.repository = repository;
        this.access = access;
        this.subscriptionRepository = subscriptionRepository;
        this.featureRepository = featureRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public PageResponse<PlanResponse> list(String status, int page, int size) {
        access.requireAdministrator();
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Order.asc("name")));
        boolean hasStatus = status != null && !status.isBlank();
        Page<Plan> results;
        if (hasStatus) {
            results = repository.findByStatus(status, pageable);
        } else {
            results = repository.findAll(pageable);
        }
        return PageResponse.from(results, PlanMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PlanResponse get(UUID id) {
        return PlanMapper.toResponse(require(id));
    }

    @Transactional
    public PlanResponse create(PlanRequest request) {
        access.requireAdministrator();
        validatePercent(request.discountPercent(), "discount");
        validatePercent(request.taxPercent(), "tax");
        validateBilling(request.billingCycle(), request.durationMonths());
        validateModules(request.modules());
        Plan plan = new Plan();
        String code = nextCode(request.name());
        PlanMapper.apply(plan, new PlanRequest(request.name(), code, request.description(), request.billingCycle(),
                request.durationMonths(),
                request.price(), request.yearlyPrice(), request.currencyCode(), request.trialDays(),
                request.monthlyVisitLimit(),
                request.userLimit(), request.status(), request.modules(), request.category(), request.setupFee(),
                request.discountPercent(),
                request.taxPercent(), request.gracePeriodDays(), request.yearlyVisitLimit(), request.storageLimitGb()));
        return PlanMapper.toResponse(repository.save(plan));
    }

    @Transactional
    public PlanResponse update(UUID id, PlanRequest request) {
        validateModules(request.modules());
        Plan plan = require(id);
        validateBilling(request.billingCycle(), request.durationMonths());
        request = new PlanRequest(request.name(), plan.getCode(), request.description(), request.billingCycle(),
                request.durationMonths(), request.price(), request.yearlyPrice(), request.currencyCode(),
                request.trialDays(), request.monthlyVisitLimit(), request.userLimit(), request.status(),
                request.modules(), request.category(), request.setupFee(), request.discountPercent(),
                request.taxPercent(), request.gracePeriodDays(), request.yearlyVisitLimit(), request.storageLimitGb());
        PlanMapper.apply(plan, request);
        return PlanMapper.toResponse(repository.save(plan));
    }

    @Transactional
    public void delete(UUID id) {
        Plan plan = require(id);
        if (subscriptionRepository.countByPlanId(id) > 0) {
            throw new BusinessValidationException("PLAN_IN_USE",
                    "Plans referenced by subscriptions cannot be deleted; deactivate the plan instead");
        }
        repository.delete(plan);
    }

    private String nextCode(String name) {
        long sequence = jdbcTemplate.queryForObject("select nextval('plan_code_seq')", Long.class);
        return "HMS-" + String.format("%04d", sequence);
    }

    private static void validatePercent(java.math.BigDecimal value, String name) {
        if (value != null && (value.signum() < 0 || value.compareTo(java.math.BigDecimal.valueOf(100)) > 0))
            throw new BusinessValidationException("PLAN_" + name.toUpperCase() + "_INVALID",
                    name + " percentage must be between 0 and 100");
    }

    private static void validateBilling(String cycle, Integer duration) {
        if (!java.util.Set.of("MONTHLY", "YEARLY", "CUSTOM", "QUARTERLY").contains(cycle))
            throw new BusinessValidationException("PLAN_BILLING_INVALID", "Unsupported billing cycle");
        if ("CUSTOM".equals(cycle) && (duration == null || duration < 1))
            throw new BusinessValidationException("PLAN_DURATION_REQUIRED",
                    "Custom billing requires duration in months");
    }

    private void validateModules(java.util.List<String> modules) {
        if (modules == null || modules.isEmpty())
            return;
        java.util.Set<String> allowed = new java.util.HashSet<>();
        for (var feature : featureRepository.findByCodeIn(modules)) {
            if ("ACTIVE".equals(feature.getStatus())) {
                allowed.add(feature.getCode());
            }
        }
        if (modules.stream().anyMatch(module -> !allowed.contains(module)))
            throw new BusinessValidationException("PLAN_MODULE_INVALID", "Plan contains an unregistered module");
    }

    public java.util.List<String> modules() {
        access.requireAdministrator();
        return java.util.List.of("PATIENT_REGISTRATION", "APPOINTMENTS_QUEUE", "DOCTOR_CONSULTATION",
                "PRESCRIPTION_MANAGEMENT", "OPD", "IPD", "LABORATORY", "RADIOLOGY", "BILLING",
                "REPORTS", "NOTIFICATIONS", "SECURITY_AUDIT");
    }

    private Plan require(UUID id) {
        access.requireAdministrator();
        Plan plan = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND_CODE, "Plan not found"));
        return plan;
    }
}

package com.hms.roles.superadmin.plans.service;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import com.hms.common.exception.ConflictException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.roles.superadmin.company.repository.CompanyRepository;
import com.hms.roles.superadmin.plans.dto.PlanRequest;
import com.hms.roles.superadmin.plans.dto.PlanResponse;
import com.hms.roles.superadmin.plans.entity.Plan;
import com.hms.roles.superadmin.plans.mapper.PlanMapper;
import com.hms.roles.superadmin.plans.repository.PlanRepository;
import com.hms.modules.subscription.repository.SubscriptionRepository;
@Service
public class PlanService {

    private static final String NOT_FOUND_CODE = "PLAN_NOT_FOUND";
    private static final String COMPANY_NOT_FOUND_CODE = "COMPANY_NOT_FOUND";
    private static final String DUPLICATE_CODE = "PLAN_CODE_DUPLICATE";

    private final PlanRepository repository;
    private final CompanyRepository companyRepository;
    private final com.hms.security.PlatformAccessService access;
    private final SubscriptionRepository subscriptionRepository;

    public PlanService(PlanRepository repository, CompanyRepository companyRepository, com.hms.security.PlatformAccessService access,
                       SubscriptionRepository subscriptionRepository) {
        this.repository = repository;
        this.companyRepository = companyRepository;
        this.access=access;
        this.subscriptionRepository = subscriptionRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<PlanResponse> list(UUID companyId, String status, int page, int size) {
        access.requireAdministrator();
        if (companyId == null) companyId=access.currentCompanyOrAll();
        else access.requireCompany(companyId);
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, PropertyPaths.path(Plan::getName)));
        boolean hasStatus = status != null && !status.isBlank();
        Page<Plan> results;
        if (companyId != null && hasStatus) {
            results = repository.findByCompanyIdAndStatus(companyId, status, pageable);
        } else if (companyId != null) {
            results = repository.findByCompanyId(companyId, pageable);
        } else if (hasStatus) {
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
        access.requireCompany(request.companyId());
        ensureUniqueCompanyCode(request.companyId(), request.code(), null);
        Plan plan = new Plan();
        PlanMapper.apply(plan, request);
        plan.setCompany(requireCompany(request.companyId()));
        return PlanMapper.toResponse(repository.save(plan));
    }

    @Transactional
    public PlanResponse update(UUID id, PlanRequest request) {
        access.requireCompany(request.companyId());
        Plan plan = require(id);
        ensureUniqueCompanyCode(request.companyId(), request.code(), id);
        PlanMapper.apply(plan, request);
        plan.setCompany(requireCompany(request.companyId()));
        return PlanMapper.toResponse(repository.save(plan));
    }

    @Transactional
    public void delete(UUID id) {
        Plan plan = require(id);
        if (subscriptionRepository.countByPlanId(id) > 0) {
            throw new BusinessValidationException("PLAN_IN_USE", "Plans referenced by subscriptions cannot be deleted; deactivate the plan instead");
        }
        repository.delete(plan);
    }

    private void ensureUniqueCompanyCode(UUID companyId, String code, UUID excludeId) {
        repository.findByCompanyIdAndCode(companyId, code).ifPresent(existing -> {
            if (excludeId == null || !existing.getId().equals(excludeId)) {
                throw new ConflictException(DUPLICATE_CODE,
                        "A plan with the same company and code already exists");
            }
        });
    }

    private Plan require(UUID id) {
        access.requireAdministrator();
        Plan plan = repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(NOT_FOUND_CODE, "Plan not found"));
        access.requireCompany(plan.getCompany() == null ? null : plan.getCompany().getId()); return plan;
    }

    private com.hms.roles.superadmin.company.entity.Company requireCompany(UUID companyId) {
        return companyRepository.findById(companyId).orElseThrow(() ->
                new ResourceNotFoundException(COMPANY_NOT_FOUND_CODE, "Company not found"));
    }

}

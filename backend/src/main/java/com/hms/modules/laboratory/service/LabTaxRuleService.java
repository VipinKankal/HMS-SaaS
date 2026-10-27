package com.hms.modules.laboratory.service;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.dto.response.LabTaxRuleResponse;
import com.hms.modules.laboratory.mapper.LabTaxRuleMapper;
import com.hms.modules.laboratory.entity.LabTaxRule;
import com.hms.modules.laboratory.repository.LabTaxRuleRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.hms.common.response.PageResponse;
import com.hms.common.pagination.PageRequests;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
public class LabTaxRuleService {

    private static final String NOT_FOUND = "LAB_TAX_RULE_NOT_FOUND";
    private static final String AUDIT_MODULE = "LABORATORY";

    private final LabTaxRuleRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final LabTaxRuleMapper mapper;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    public LabTaxRuleService(LabTaxRuleRepository repository, AuthorizationService authorizationService,
            AuditService auditService, LabTaxRuleMapper mapper, org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.mapper = mapper;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PageResponse<LabTaxRuleResponse> list(String status, int page, int size) {
        authorizationService.requireRole("HOSPITAL_OWNER");
        UUID organizationId = authorizationService.requireOrganizationId();
        Pageable pageable = PageRequests.of(page, size);
        return PageResponse.from(repository.search(organizationId, status, pageable), mapper::toResponse);
    }

    public record TaxRuleCreateRequest(String ruleName, String serviceCategory, BigDecimal applicableRate,
            Instant effectiveFrom, UUID branchId, String exemptionClassification) { }

    @Transactional
    public LabTaxRuleResponse create(TaxRuleCreateRequest request) {
        authorizationService.requireRole("HOSPITAL_OWNER");
        UUID organizationId = authorizationService.requireOrganizationId();
        if(request==null) throw new BusinessValidationException("LAB_TAX_RULE_INVALID","Tax draft is required");
        if(request.branchId()!=null && !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from branches where id=? and organization_id=?",Integer.class,request.branchId(),organizationId)))
            throw new BusinessValidationException("LAB_BRANCH_ACCESS_DENIED","Branch unavailable in your hospital");
        if (request.ruleName == null || request.ruleName.isBlank()) {
            throw new BusinessValidationException("LAB_TAX_RULE_INVALID", "Tax rule name is required");
        }
        if (request.serviceCategory == null || request.serviceCategory.isBlank()) {
            throw new BusinessValidationException("LAB_TAX_RULE_INVALID", "Service category is required");
        }
        if (request.applicableRate == null || request.applicableRate.signum() < 0 || request.applicableRate.stripTrailingZeros().scale()>4 || request.applicableRate.precision()-request.applicableRate.scale()>15) {
            throw new BusinessValidationException("LAB_TAX_RULE_INVALID", "Applicable rate must be nonnegative");
        }
        if (request.effectiveFrom == null) {
            throw new BusinessValidationException("LAB_TAX_RULE_INVALID", "Effective date is required");
        }
        LabTaxRule rule = new LabTaxRule();
        rule.setOrganizationId(organizationId);
        rule.setRuleName(request.ruleName.trim());
        rule.setServiceCategory(request.serviceCategory.trim());
        rule.setApplicableRate(request.applicableRate);
        rule.setEffectiveFrom(request.effectiveFrom);
        rule.setBranchId(request.branchId);
        rule.setExemptionClassification(request.exemptionClassification);
        rule.setStatus("DRAFT");
        rule.setCreatedBy(authorizationService.currentUserId());
        var saved = repository.save(rule);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "LAB_TAX_RULE_CREATE", "LabTaxRule", saved.getId()).withOrganization(organizationId));
        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public LabTaxRuleResponse get(UUID id) {
        authorizationService.requireRole("HOSPITAL_OWNER");
        UUID organizationId = authorizationService.requireOrganizationId();
        return repository.findById(id)
                .filter(t -> organizationId.equals(t.getOrganizationId()))
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND, "Laboratory tax rule not found"));
    }

    /** Publishing a tax rule for live billing is BLOCKED until verified laboratory service tax treatment exists. */
    @Transactional
    public LabTaxRuleResponse publish(UUID id) {
        authorizationService.requireRole("HOSPITAL_OWNER");
        throw new BusinessValidationException("LAB_TAX_RULE_POLICY_BLOCKED",
                "Tax rule publication for live billing is blocked: verified laboratory service tax treatment is required");
    }
}

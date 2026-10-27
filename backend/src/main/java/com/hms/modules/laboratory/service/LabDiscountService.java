package com.hms.modules.laboratory.service;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.laboratory.dto.response.LabDiscountResponse;
import com.hms.modules.laboratory.mapper.LabDiscountMapper;
import com.hms.modules.laboratory.entity.LabDiscount;
import com.hms.modules.laboratory.repository.LabDiscountRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.hms.common.response.PageResponse;
import com.hms.common.pagination.PageRequests;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
public class LabDiscountService {

    private static final String NOT_FOUND = "LAB_DISCOUNT_NOT_FOUND";
    private static final String AUDIT_MODULE = "LABORATORY";

    private final LabDiscountRepository repository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final LabDiscountMapper mapper;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    public LabDiscountService(LabDiscountRepository repository, AuthorizationService authorizationService,
            AuditService auditService, LabDiscountMapper mapper, org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.mapper = mapper;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PageResponse<LabDiscountResponse> list(String status, String eligibleType, int page, int size) {
        authorizationService.requireRole("HOSPITAL_OWNER");
        UUID organizationId = authorizationService.requireOrganizationId();
        Pageable pageable = PageRequests.of(page, size);
        return PageResponse.from(repository.search(organizationId, status, eligibleType, pageable), mapper::toResponse);
    }

    public record DiscountCreateRequest(String name, String kind, BigDecimal value, String eligibleType,
            UUID eligibleId, UUID branchId, Instant effectiveFrom, Instant effectiveUntil, String reason) { }

    @Transactional
    public LabDiscountResponse create(DiscountCreateRequest request) {
        authorizationService.requireRole("HOSPITAL_OWNER");
        UUID organizationId = authorizationService.requireOrganizationId();
        if(request==null) throw new BusinessValidationException("LAB_DISCOUNT_INVALID","Discount is required");
        if(request.branchId()!=null && !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from branches where id=? and organization_id=?",Integer.class,request.branchId(),organizationId)))
            throw new BusinessValidationException("LAB_BRANCH_ACCESS_DENIED","Branch unavailable in your hospital");
        String table="TEST".equals(request.eligibleType())?"lab_test_masters":"lab_packages";
        if(request.eligibleId()==null || !Integer.valueOf(1).equals(jdbc.queryForObject("select count(*) from "+table+" where id=? and organization_id=?",Integer.class,request.eligibleId(),organizationId)))
            throw new BusinessValidationException("LAB_DISCOUNT_INVALID","Eligible service must belong to your hospital");
        if(request.effectiveUntil()!=null && (request.effectiveFrom()==null || !request.effectiveUntil().isAfter(request.effectiveFrom())))
            throw new BusinessValidationException("LAB_DISCOUNT_INVALID","End date must follow the effective date");
        if (request.name == null || request.name.isBlank() || request.name.length()>200) {
            throw new BusinessValidationException("LAB_DISCOUNT_INVALID", "Discount name is required");
        }
        if (!"PERCENTAGE".equals(request.kind) && !"FIXED".equals(request.kind)) {
            throw new BusinessValidationException("LAB_DISCOUNT_INVALID", "Discount kind must be PERCENTAGE or FIXED");
        }
        if (request.value == null || request.value.signum() < 0 || request.value.stripTrailingZeros().scale()>4 || request.value.precision()-request.value.scale()>15) {
            throw new BusinessValidationException("LAB_DISCOUNT_INVALID", "Discount value must be nonnegative");
        }
        if ("PERCENTAGE".equals(request.kind) && request.value.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BusinessValidationException("LAB_DISCOUNT_INVALID", "Percentage discount must not exceed 100");
        }
        if (request.eligibleType == null || (!"TEST".equals(request.eligibleType) && !"PACKAGE".equals(request.eligibleType))) {
            throw new BusinessValidationException("LAB_DISCOUNT_INVALID", "Eligible type must be TEST or PACKAGE");
        }
        if (request.effectiveFrom == null) {
            throw new BusinessValidationException("LAB_DISCOUNT_INVALID", "Effective date is required");
        }
        LabDiscount discount = new LabDiscount();
        discount.setOrganizationId(organizationId);
        discount.setName(request.name.trim());
        discount.setKind(request.kind);
        discount.setValue(request.value);
        discount.setEligibleType(request.eligibleType);
        discount.setEligibleId(request.eligibleId);
        discount.setBranchId(request.branchId);
        discount.setEffectiveFrom(request.effectiveFrom);
        discount.setEffectiveUntil(request.effectiveUntil);
        discount.setReason(request.reason);
        discount.setStatus("DRAFT");
        discount.setCreatedBy(authorizationService.currentUserId());
        var saved = repository.save(discount);
        auditService.record(AuditService.AuditEntry.of(AUDIT_MODULE, "LAB_DISCOUNT_CREATE", "LabDiscount", saved.getId()).withOrganization(organizationId));
        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public LabDiscountResponse get(UUID id) {
        authorizationService.requireRole("HOSPITAL_OWNER");
        UUID organizationId = authorizationService.requireOrganizationId();
        return repository.findById(id)
                .filter(d -> organizationId.equals(d.getOrganizationId()))
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND, "Laboratory discount not found"));
    }

    /** Activating a discount for live billing is BLOCKED until an approved discount stacking/eligibility policy exists. */
    @Transactional
    public LabDiscountResponse activate(UUID id) {
        authorizationService.requireRole("HOSPITAL_OWNER");
        throw new BusinessValidationException("LAB_DISCOUNT_POLICY_BLOCKED",
                "Discount activation for live billing is blocked: approved discount stacking, eligibility and approval policy is required");
    }
}

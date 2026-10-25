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

    public LabDiscountService(LabDiscountRepository repository, AuthorizationService authorizationService,
            AuditService auditService, LabDiscountMapper mapper) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.mapper = mapper;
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
        if (request.name == null || request.name.isBlank()) {
            throw new BusinessValidationException("LAB_DISCOUNT_INVALID", "Discount name is required");
        }
        if (!"PERCENTAGE".equals(request.kind) && !"FIXED".equals(request.kind)) {
            throw new BusinessValidationException("LAB_DISCOUNT_INVALID", "Discount kind must be PERCENTAGE or FIXED");
        }
        if (request.value == null || request.value.signum() < 0) {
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

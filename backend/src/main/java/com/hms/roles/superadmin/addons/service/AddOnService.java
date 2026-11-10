package com.hms.roles.superadmin.addons.service;

import java.util.List;
import java.util.UUID;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.roles.superadmin.addons.dto.*;
import com.hms.roles.superadmin.addons.entity.AddOn;
import com.hms.roles.superadmin.addons.repository.AddOnRepository;
import com.hms.roles.superadmin.addons.repository.AddOnAssignmentRepository;
import com.hms.security.PlatformAccessService;
import com.hms.common.code.DisplayCodeService;

@Service
public class AddOnService {
    private final AddOnRepository repository;
    private final AddOnAssignmentRepository assignments;
    private final PlatformAccessService access;
    private final DisplayCodeService displayCodes;

    public AddOnService(AddOnRepository repository, AddOnAssignmentRepository assignments, PlatformAccessService access,
            DisplayCodeService displayCodes) {
        this.repository = repository;
        this.assignments = assignments;
        this.access = access;
        this.displayCodes = displayCodes;
    }

    @Transactional(readOnly = true)
    public PageResponse<AddOnResponse> list(String status, int page, int size) {
        access.requireAdministrator();
        var p = PageRequests.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        var result = status == null || status.isBlank() ? repository.findAll(p) : repository.findByStatus(status, p);
        return PageResponse.from(result, this::response);
    }

    @Transactional(readOnly = true)
    public AddOnResponse get(UUID id) {
        return response(require(id));
    }

    @Transactional
    public AddOnResponse create(AddOnRequest request) {
        access.requireAdministrator();
        validate(request);
        String code = nextCode(request.name());
        unique(code, null);
        AddOn item = new AddOn();
        apply(item, withCode(request, code));
        return response(repository.save(item));
    }

    @Transactional
    public AddOnResponse update(UUID id, AddOnRequest request) {
        access.requireAdministrator();
        validate(request);
        AddOn item = require(id);
        if (!"ACTIVE".equals(request.status()) && assignments.countByAddOnIdAndStatus(id, "ACTIVE") > 0)
            throw new ConflictException("ADD_ON_ACTIVE_ASSIGNMENTS",
                    "Status cannot invalidate active customer entitlements");
        apply(item, withCode(request, item.getCode()));
        return response(repository.save(item));
    }

    @Transactional
    public void delete(UUID id) {
        AddOn item = require(id);
        if (assignments.countByAddOnId(id) > 0)
            throw new ConflictException("ADD_ON_IN_USE", "Add-ons referenced by subscriptions cannot be removed");
        repository.delete(item);
    }

    private AddOn require(UUID id) {
        access.requireAdministrator();
        AddOn item = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ADD_ON_NOT_FOUND", "Add-on not found"));
        return item;
    }

    private void unique(String code, UUID exclude) {
        repository.findByCode(code).ifPresent(existing -> {
            if (exclude == null || !existing.getId().equals(exclude))
                throw new ConflictException("ADD_ON_CODE_DUPLICATE", "An add-on with the same code already exists");
        });
    }

    private String nextCode(String name) {
        return displayCodes.next("addon_code_seq", "ADD-");
    }

    private AddOnRequest withCode(AddOnRequest r, String code) {
        return new AddOnRequest(r.name(), code, r.category(), r.entitlement(), r.price(), r.billing(), r.status(),
                r.eligiblePlanCodes(), r.planCategory(), r.description(), r.setupFee(), r.discountPercent(),
                r.taxPercent(), r.entitlementQuantity(), r.entitlementUnit(), r.pricingType(),
                r.customDurationMonths());
    }

    private void validate(AddOnRequest r) {
        if (!List.of("MONTHLY", "YEARLY", "CUSTOM").contains(r.billing()))
            throw new ConflictException("ADD_ON_BILLING_INVALID", "Unsupported billing cycle");
        if ("CUSTOM".equals(r.billing()) && (r.customDurationMonths() == null || r.customDurationMonths() < 1))
            throw new ConflictException("ADD_ON_DURATION_REQUIRED", "Custom billing requires duration in months");
        if (r.discountPercent() != null
                && (r.discountPercent().signum() < 0 || r.discountPercent().compareTo(BigDecimal.valueOf(100)) > 0))
            throw new ConflictException("ADD_ON_DISCOUNT_INVALID", "Discount must be between 0 and 100");
        if (r.taxPercent() != null
                && (r.taxPercent().signum() < 0 || r.taxPercent().compareTo(BigDecimal.valueOf(100)) > 0))
            throw new ConflictException("ADD_ON_TAX_INVALID", "GST must be between 0 and 100");
    }

    private void apply(AddOn item, AddOnRequest request) {
        item.setName(request.name());
        item.setCode(request.code());
        item.setCategory(request.category());
        item.setEntitlement(request.entitlement());
        item.setPrice(request.price());
        item.setBilling(request.billing());
        item.setStatus(request.status() == null || request.status().isBlank() ? "DRAFT" : request.status());
        item.setEligiblePlanCodes(request.eligiblePlanCodes() == null ? List.of() : request.eligiblePlanCodes());
        item.setPlanCategory(request.planCategory() == null ? "STANDARD" : request.planCategory());
        item.setDescription(request.description());
        item.setSetupFee(request.setupFee());
        item.setDiscountPercent(request.discountPercent());
        item.setTaxPercent(request.taxPercent());
        item.setEntitlementQuantity(request.entitlementQuantity());
        item.setEntitlementUnit(request.entitlementUnit());
        item.setPricingType(request.pricingType() == null ? "RECURRING" : request.pricingType());
        item.setCustomDurationMonths(request.customDurationMonths());
    }

    private AddOnResponse response(AddOn item) {
        BigDecimal price = item.getPrice() == null ? BigDecimal.ZERO
                : item.getPrice().setScale(2, RoundingMode.HALF_UP);
        BigDecimal discount = price
                .multiply(item.getDiscountPercent() == null ? BigDecimal.ZERO : item.getDiscountPercent())
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal gst = item.getTaxPercent() == null ? BigDecimal.ZERO
                : price.multiply(item.getTaxPercent()).divide(BigDecimal.valueOf(100).add(item.getTaxPercent()), 2,
                        RoundingMode.HALF_UP);
        BigDecimal setup = item.getSetupFee() == null ? BigDecimal.ZERO
                : item.getSetupFee().setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = price.subtract(discount).add(setup).setScale(2, RoundingMode.HALF_UP);
        int duration = "YEARLY".equals(item.getBilling()) ? 12
                : "CUSTOM".equals(item.getBilling())
                        ? item.getCustomDurationMonths() == null ? 1 : item.getCustomDurationMonths()
                        : 1;
        BigDecimal monthly = price.subtract(discount).divide(BigDecimal.valueOf(duration), 2, RoundingMode.HALF_UP);
        return new AddOnResponse(item.getId(), item.getName(), item.getCode(), item.getCategory(),
                item.getEntitlement(), item.getPrice(), item.getBilling(), item.getStatus(),
                item.getEligiblePlanCodes() == null ? List.of() : item.getEligiblePlanCodes(), item.getCreatedAt(),
                item.getUpdatedAt(), item.getPlanCategory(), item.getDescription(), item.getSetupFee(),
                item.getDiscountPercent(), item.getTaxPercent(), item.getEntitlementQuantity(),
                item.getEntitlementUnit(), item.getPricingType(), item.getCustomDurationMonths(), discount, gst, total,
                monthly);
    }
}

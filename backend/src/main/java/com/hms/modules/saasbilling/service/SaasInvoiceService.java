package com.hms.modules.saasbilling.service;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.saasbilling.dto.request.SaasInvoiceCreateRequest;
import com.hms.modules.saasbilling.dto.request.SaasInvoiceItemRequest;
import com.hms.modules.saasbilling.dto.response.SaasInvoiceItemResponse;
import com.hms.modules.saasbilling.dto.response.SaasInvoiceResponse;
import com.hms.modules.saasbilling.dto.response.SaasTaxRecordResponse;
import com.hms.modules.saasbilling.entity.SaasCoupon;
import com.hms.modules.saasbilling.entity.SaasCouponUsage;
import com.hms.modules.saasbilling.entity.SaasDiscount;
import com.hms.modules.saasbilling.entity.SaasInvoice;
import com.hms.modules.saasbilling.entity.SaasInvoiceItem;
import com.hms.modules.saasbilling.entity.SaasTaxRecord;
import com.hms.modules.saasbilling.mapper.SaasInvoiceItemMapper;
import com.hms.modules.saasbilling.mapper.SaasInvoiceMapper;
import com.hms.modules.saasbilling.repository.SaasCouponRepository;
import com.hms.modules.saasbilling.repository.SaasCouponUsageRepository;
import com.hms.modules.saasbilling.repository.SaasDiscountRepository;
import com.hms.modules.saasbilling.repository.SaasInvoiceItemRepository;
import com.hms.modules.saasbilling.repository.SaasInvoiceRepository;
import com.hms.modules.saasbilling.repository.SaasTaxRecordRepository;
import com.hms.modules.saasbilling.SaasDiscountResponse;
import com.hms.modules.saasbilling.policy.SaasInvoiceStatusTransitionPolicy;
/**
 * SaaS invoice lifecycle. Access is restricted to SUPER_ADMIN and COMPANY_ADMIN; hospital roles and
 * patient identities are always denied. Amounts are always computed on the server.
 */
@Service
public class SaasInvoiceService {

    private static final String INVOICE_NOT_FOUND_CODE = "SAAS_INVOICE_NOT_FOUND";
    private static final String COUPON_NOT_FOUND_CODE = "SAAS_COUPON_NOT_FOUND";
    private static final String AUDIT_MODULE = "SAAS_BILLING";
    private static final String AUDIT_ENTITY_TYPE = "SaasInvoice";
    private static final String SEQUENCE_INVOICE = "SAAS_INVOICE";
    private static final String INVOICE_PREFIX = "SINV-";
    private static final String STATUS_DRAFT = "DRAFT";
    private static final String STATUS_ISSUED = "ISSUED";
    private static final String STATUS_CANCELLED = "CANCELLED";
    private static final String DISCOUNT_PERCENTAGE = "PERCENTAGE";
    private static final String DISCOUNT_FIXED = "FIXED";
    private static final String COUPON_STATUS_ACTIVE = "ACTIVE";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int MONEY_SCALE = 4;

    private final SaasInvoiceRepository repository;
    private final SaasInvoiceItemRepository itemRepository;
    private final SaasDiscountRepository discountRepository;
    private final SaasTaxRecordRepository taxRecordRepository;
    private final SaasCouponRepository couponRepository;
    private final SaasCouponUsageRepository couponUsageRepository;
    private final OrganizationRepository organizationRepository;
    private final SaasInvoiceStatusTransitionPolicy transitionPolicy;
    private final NumberingService numberingService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public SaasInvoiceService(SaasInvoiceRepository repository,
                              SaasInvoiceItemRepository itemRepository,
                              SaasDiscountRepository discountRepository,
                              SaasTaxRecordRepository taxRecordRepository,
                              SaasCouponRepository couponRepository,
                              SaasCouponUsageRepository couponUsageRepository,
                              OrganizationRepository organizationRepository,
                              SaasInvoiceStatusTransitionPolicy transitionPolicy,
                              NumberingService numberingService,
                              AuthorizationService authorizationService,
                              AuditService auditService) {
        this.repository = repository;
        this.itemRepository = itemRepository;
        this.discountRepository = discountRepository;
        this.taxRecordRepository = taxRecordRepository;
        this.couponRepository = couponRepository;
        this.couponUsageRepository = couponUsageRepository;
        this.organizationRepository = organizationRepository;
        this.transitionPolicy = transitionPolicy;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public SaasInvoiceResponse create(SaasInvoiceCreateRequest request) {
        Scope scope = resolveScope(request.companyId(), request.organizationId());
        UUID companyId = scope.companyId();
        UUID organizationId = scope.organizationId();
        UUID branchId = request.branchId();
        Instant now = Instant.now();

        List<SaasInvoiceItem> items = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (SaasInvoiceItemRequest itemRequest : request.items()) {
            BigDecimal amount = itemRequest.quantity().multiply(itemRequest.unitPrice())
                    .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            SaasInvoiceItem item = new SaasInvoiceItem();
            item.setPlanId(itemRequest.planId());
            item.setDescription(itemRequest.description());
            item.setQuantity(itemRequest.quantity());
            item.setUnitPrice(itemRequest.unitPrice());
            item.setPriceSnapshot(itemRequest.unitPrice());
            item.setAmount(amount);
            item.setCreatedAt(now);
            item.setUpdatedAt(now);
            items.add(item);
            subtotal = subtotal.add(amount);
        }

        BigDecimal couponDiscount = BigDecimal.ZERO;
        SaasCoupon coupon = null;
        if (request.couponCode() != null && !request.couponCode().isBlank()) {
            coupon = resolveCoupon(companyId, request.couponCode().trim());
            validateCouponUsable(coupon, organizationId, now);
            couponDiscount = computeCouponDiscount(coupon, subtotal);
        }
        BigDecimal manualDiscount = resolveManualDiscount(request, subtotal);
        BigDecimal totalDiscount = couponDiscount.add(manualDiscount);
        if (totalDiscount.compareTo(subtotal) > 0) {
            throw new ConflictException("SAAS_INVOICE_DISCOUNT_EXCEEDS_SUBTOTAL",
                    "Discount cannot exceed the invoice subtotal");
        }

        BigDecimal taxable = subtotal.subtract(totalDiscount);
        BigDecimal taxRate = request.taxRate() == null ? BigDecimal.ZERO : request.taxRate();
        BigDecimal totalTax = taxRate.signum() > 0
                ? taxable.multiply(taxRate).divide(HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal rawTotal = taxable.add(totalTax);
        BigDecimal grandTotal = rawTotal.setScale(0, RoundingMode.HALF_UP);
        BigDecimal roundOff = grandTotal.subtract(rawTotal);

        SaasInvoice invoice = new SaasInvoice();
        invoice.setCompanyId(companyId);
        invoice.setOrganizationId(organizationId);
        invoice.setBranchId(branchId);
        invoice.setSubscriptionId(request.subscriptionId());
        invoice.setStatus(STATUS_DRAFT);
        invoice.setInvoiceNumber(numberingService.next(SEQUENCE_INVOICE, organizationId, null, INVOICE_PREFIX));
        invoice.setSubtotal(subtotal);
        invoice.setDiscountAmount(totalDiscount);
        invoice.setTaxableAmount(taxable);
        invoice.setTaxAmount(totalTax);
        invoice.setRoundOff(roundOff);
        invoice.setGrandTotal(grandTotal);
        invoice.setPaidAmount(BigDecimal.ZERO);
        invoice.setOutstandingAmount(grandTotal);
        invoice.setDueAt(request.dueAt());
        invoice.setCreatedAt(now);
        invoice.setUpdatedAt(now);
        SaasInvoice saved = repository.save(invoice);

        for (SaasInvoiceItem item : items) {
            item.setSaasInvoiceId(saved.getId());
        }
        itemRepository.saveAll(items);

        List<SaasTaxRecord> taxRecords = buildTaxRecords(items, taxable, totalTax, taxRate, request, saved, now);
        taxRecordRepository.saveAll(taxRecords);

        if (coupon != null && couponDiscount.signum() > 0) {
            SaasDiscount couponDiscountRow = new SaasDiscount();
            couponDiscountRow.setSaasInvoiceId(saved.getId());
            couponDiscountRow.setDiscountType("COUPON");
            couponDiscountRow.setDescription("Coupon " + coupon.getCode());
            couponDiscountRow.setAmount(couponDiscount);
            couponDiscountRow.setCreatedAt(now);
            couponDiscountRow.setUpdatedAt(now);
            discountRepository.save(couponDiscountRow);

            SaasCouponUsage usage = new SaasCouponUsage();
            usage.setCouponId(coupon.getId());
            usage.setOrganizationId(organizationId);
            usage.setBranchId(branchId);
            usage.setSaasInvoiceId(saved.getId());
            usage.setDiscountAmount(couponDiscount);
            usage.setUsedAt(now);
            usage.setCreatedAt(now);
            couponUsageRepository.save(usage);
        }
        if (manualDiscount.signum() > 0) {
            SaasDiscount discount = new SaasDiscount();
            discount.setSaasInvoiceId(saved.getId());
            discount.setDiscountType(resolveDiscountType(request));
            discount.setDescription(request.discountDescription());
            discount.setPercentage(request.discountPercentage());
            discount.setAmount(manualDiscount);
            discount.setCreatedAt(now);
            discount.setUpdatedAt(now);
            discountRepository.save(discount);
        }

        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAAS_INVOICE_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return buildResponse(saved);
    }

    private static List<SaasTaxRecord> buildTaxRecords(List<SaasInvoiceItem> items, BigDecimal taxable,
                                                       BigDecimal totalTax, BigDecimal taxRate,
                                                       SaasInvoiceCreateRequest request,
                                                       SaasInvoice invoice, Instant now) {
        List<SaasTaxRecord> taxRecords = new ArrayList<>();
        if (taxRate.signum() <= 0 || totalTax.signum() <= 0) {
            return taxRecords;
        }
        BigDecimal subtotal = items.stream().map(value -> value.getAmount())
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        BigDecimal allocatedTaxable = BigDecimal.ZERO;
        BigDecimal allocatedTax = BigDecimal.ZERO;
        for (int i = 0; i < items.size(); i++) {
            SaasInvoiceItem item = items.get(i);
            BigDecimal itemTaxable;
            BigDecimal itemTax;
            if (i == items.size() - 1) {
                itemTaxable = taxable.subtract(allocatedTaxable);
                itemTax = totalTax.subtract(allocatedTax);
            } else {
                itemTaxable = subtotal.signum() == 0 ? BigDecimal.ZERO
                        : item.getAmount().multiply(taxable)
                                .divide(subtotal, MONEY_SCALE, RoundingMode.HALF_UP);
                itemTax = itemTaxable.multiply(taxRate).divide(HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP);
                allocatedTaxable = allocatedTaxable.add(itemTaxable);
                allocatedTax = allocatedTax.add(itemTax);
            }
            SaasTaxRecord taxRecord = new SaasTaxRecord();
            taxRecord.setSaasInvoiceId(invoice.getId());
            taxRecord.setSaasInvoiceItemId(item.getId());
            taxRecord.setTaxName(request.taxName() == null ? "SAAS_TAX" : request.taxName());
            taxRecord.setTaxCode(request.taxCode());
            taxRecord.setRate(taxRate);
            taxRecord.setTaxableAmount(itemTaxable);
            taxRecord.setTaxAmount(itemTax);
            taxRecord.setCreatedAt(now);
            taxRecords.add(taxRecord);
        }
        return taxRecords;
    }

    @Transactional(readOnly = true)
    public PageResponse<SaasInvoiceResponse> list(UUID companyId, UUID organizationId, String status,
                                                  int page, int size) {
        UUID filterCompany = resolveListCompanyFilter(companyId);
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(SaasInvoice::getCreatedAt)));
        Page<SaasInvoice> results = repository.search(filterCompany, organizationId, status, pageRequest);
        return PageResponse.from(results, this::buildResponse);
    }

    @Transactional(readOnly = true)
    public SaasInvoiceResponse get(UUID id) {
        SaasInvoice invoice = require(id);
        requireInvoiceAccess(invoice);
        return buildResponse(invoice);
    }

    @Transactional
    public SaasInvoiceResponse issue(UUID id) {
        SaasInvoice invoice = requireForUpdate(id);
        requireInvoiceAccess(invoice);
        transitionPolicy.validate(invoice.getStatus(), STATUS_ISSUED);
        invoice.setStatus(STATUS_ISSUED);
        invoice.setIssuedAt(Instant.now());
        invoice.setUpdatedAt(Instant.now());
        SaasInvoice saved = repository.save(invoice);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAAS_INVOICE_ISSUE", AUDIT_ENTITY_TYPE, saved.getId()));
        return buildResponse(saved);
    }

    @Transactional
    public SaasInvoiceResponse cancel(UUID id) {
        SaasInvoice invoice = requireForUpdate(id);
        requireInvoiceAccess(invoice);
        transitionPolicy.validate(invoice.getStatus(), STATUS_CANCELLED);
        invoice.setStatus(STATUS_CANCELLED);
        invoice.setUpdatedAt(Instant.now());
        SaasInvoice saved = repository.save(invoice);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAAS_INVOICE_CANCEL", AUDIT_ENTITY_TYPE, saved.getId()));
        return buildResponse(saved);
    }

    SaasInvoiceResponse buildResponse(SaasInvoice invoice) {
        List<SaasInvoiceItemResponse> items = itemRepository.findBySaasInvoiceId(invoice.getId()).stream()
                .map(SaasInvoiceItemMapper::toResponse).toList();
        List<SaasDiscountResponse> discounts = discountRepository.findBySaasInvoiceId(invoice.getId()).stream()
                .map(d -> new SaasDiscountResponse(d.getId(), d.getSaasInvoiceId(), d.getDiscountType(),
                        d.getDescription(), d.getPercentage(), d.getAmount(), d.getCreatedAt(), d.getUpdatedAt()))
                .toList();
        List<SaasTaxRecordResponse> taxes = taxRecordRepository.findBySaasInvoiceId(invoice.getId()).stream()
                .map(t -> new SaasTaxRecordResponse(t.getId(), t.getSaasInvoiceId(), t.getSaasInvoiceItemId(),
                        t.getTaxName(), t.getTaxCode(), t.getRate(), t.getTaxableAmount(), t.getTaxAmount(),
                        t.getCreatedAt()))
                .toList();
        return SaasInvoiceMapper.toResponse(invoice, items, discounts, taxes);
    }

    SaasInvoice require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(INVOICE_NOT_FOUND_CODE, "SaaS invoice not found"));
    }

    private SaasInvoice requireForUpdate(UUID id) {
        return repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(INVOICE_NOT_FOUND_CODE, "SaaS invoice not found"));
    }

    void requireInvoiceAccess(SaasInvoice invoice) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        var user = authorizationService.currentUser();
        if (!user.hasRole("SUPER_ADMIN")) {
            if (user.companyId() == null || invoice.getCompanyId() == null
                    || !invoice.getCompanyId().equals(user.companyId())) {
                throw new ResourceNotFoundException(INVOICE_NOT_FOUND_CODE, "SaaS invoice not found");
            }
        }
    }

    UUID resolveListCompanyFilter(UUID requestedCompanyId) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        var user = authorizationService.currentUser();
        if (user.hasRole("SUPER_ADMIN")) {
            return requestedCompanyId;
        }
        if (user.companyId() == null) {
            throw new AuthorizationException("COMPANY_CONTEXT_REQUIRED", "No company context is available");
        }
        if (requestedCompanyId != null && !requestedCompanyId.equals(user.companyId())) {
            throw new AuthorizationException("COMPANY_ACCESS_DENIED", "Resource belongs to a different company");
        }
        return user.companyId();
    }

    private Scope resolveScope(UUID requestedCompanyId, UUID requestedOrganizationId) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        var user = authorizationService.currentUser();
        UUID companyId;
        if (user.hasRole("SUPER_ADMIN")) {
            companyId = requestedCompanyId;
        } else {
            companyId = user.companyId();
            if (companyId == null) {
                throw new AuthorizationException("COMPANY_CONTEXT_REQUIRED", "No company context is available");
            }
            if (requestedCompanyId != null && !requestedCompanyId.equals(companyId)) {
                throw new AuthorizationException("COMPANY_ACCESS_DENIED", "Resource belongs to a different company");
            }
        }
        if (requestedOrganizationId != null) {
            if (companyId != null) {
                if (organizationRepository.findByIdAndCompanyId(requestedOrganizationId, companyId).isEmpty()) {
                    throw new AuthorizationException("ORGANIZATION_ACCESS_DENIED",
                            "Organization does not belong to the company");
                }
            } else if (organizationRepository.findById(requestedOrganizationId).isEmpty()) {
                throw new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organization not found");
            }
        }
        return new Scope(companyId, requestedOrganizationId);
    }

    private SaasCoupon resolveCoupon(UUID companyId, String code) {
        if (companyId != null) {
            var scoped = couponRepository.findByCompanyIdAndCode(companyId, code);
            if (scoped.isPresent()) {
                return scoped.get();
            }
        }
        return couponRepository.findByCompanyIdIsNullAndCode(code).orElseThrow(() ->
                new ResourceNotFoundException(COUPON_NOT_FOUND_CODE, "SaaS coupon not found"));
    }

    private void validateCouponUsable(SaasCoupon coupon, UUID organizationId, Instant now) {
        if (coupon.getStatus() == null || !COUPON_STATUS_ACTIVE.equalsIgnoreCase(coupon.getStatus())) {
            throw new ConflictException("SAAS_COUPON_NOT_ACTIVE", "Coupon is not active");
        }
        if (coupon.getValidFrom() != null && now.isBefore(coupon.getValidFrom())) {
            throw new ConflictException("SAAS_COUPON_NOT_YET_VALID", "Coupon is not yet valid");
        }
        if (coupon.getValidTo() != null && now.isAfter(coupon.getValidTo())) {
            throw new ConflictException("SAAS_COUPON_EXPIRED", "Coupon has expired");
        }
        if (coupon.getMaxTotalUsages() != null
                && couponUsageRepository.countByCouponId(coupon.getId()) >= coupon.getMaxTotalUsages()) {
            throw new ConflictException("SAAS_COUPON_USAGE_LIMIT_REACHED", "Coupon usage limit reached");
        }
        if (organizationId != null && coupon.getMaxUsagesPerOrganization() != null
                && couponUsageRepository.countByCouponIdAndOrganizationId(coupon.getId(), organizationId)
                >= coupon.getMaxUsagesPerOrganization()) {
            throw new ConflictException("SAAS_COUPON_ORG_USAGE_LIMIT_REACHED",
                    "Coupon usage limit reached for this organization");
        }
    }

    private static BigDecimal computeCouponDiscount(SaasCoupon coupon, BigDecimal subtotal) {
        BigDecimal discount;
        if (DISCOUNT_PERCENTAGE.equalsIgnoreCase(coupon.getDiscountType())) {
            discount = subtotal.multiply(coupon.getDiscountValue())
                    .divide(HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP);
        } else if (DISCOUNT_FIXED.equalsIgnoreCase(coupon.getDiscountType())) {
            discount = coupon.getDiscountValue();
        } else {
            throw new BusinessValidationException("SAAS_COUPON_DISCOUNT_TYPE_UNSUPPORTED",
                    "Unsupported coupon discount type");
        }
        if (coupon.getMaxDiscountAmount() != null && discount.compareTo(coupon.getMaxDiscountAmount()) > 0) {
            discount = coupon.getMaxDiscountAmount();
        }
        if (discount.compareTo(subtotal) > 0) {
            discount = subtotal;
        }
        return discount.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal resolveManualDiscount(SaasInvoiceCreateRequest request, BigDecimal subtotal) {
        if (DISCOUNT_PERCENTAGE.equals(request.discountType()) && request.discountPercentage() != null) {
            return subtotal.multiply(request.discountPercentage())
                    .divide(HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP);
        }
        if (DISCOUNT_FIXED.equals(request.discountType()) && request.discountAmount() != null) {
            return request.discountAmount();
        }
        if (request.discountType() != null
                && !DISCOUNT_PERCENTAGE.equals(request.discountType())
                && !DISCOUNT_FIXED.equals(request.discountType())) {
            throw new BusinessValidationException("SAAS_INVOICE_DISCOUNT_TYPE_UNSUPPORTED",
                    "Unsupported discount type");
        }
        return BigDecimal.ZERO;
    }

    private static String resolveDiscountType(SaasInvoiceCreateRequest request) {
        if (DISCOUNT_PERCENTAGE.equals(request.discountType())) {
            return DISCOUNT_PERCENTAGE;
        }
        if (DISCOUNT_FIXED.equals(request.discountType())) {
            return DISCOUNT_FIXED;
        }
        return null;
    }

    private record Scope(UUID companyId, UUID organizationId) { }
}

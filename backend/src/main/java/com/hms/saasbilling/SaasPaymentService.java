package com.hms.saasbilling;

import com.hms.audit.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.common.security.AuthorizationService;
import com.hms.opd.NumberingService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * SaaS payment capture against an issued invoice. Only SUPER_ADMIN and COMPANY_ADMIN may pay; the
 * payment amount is validated against the locked invoice outstanding balance.
 */
@Service
public class SaasPaymentService {

    private static final String INVOICE_NOT_FOUND_CODE = "SAAS_INVOICE_NOT_FOUND";
    private static final String PAYMENT_NOT_FOUND_CODE = "SAAS_PAYMENT_NOT_FOUND";
    private static final String AUDIT_MODULE = "SAAS_BILLING";
    private static final String AUDIT_ENTITY_TYPE = "SaasPayment";
    private static final String SEQUENCE_PAYMENT = "SAAS_PAYMENT";
    private static final String PAYMENT_PREFIX = "SPAY-";
    private static final String SEQUENCE_RECEIPT = "SAAS_RECEIPT";
    private static final String RECEIPT_PREFIX = "SRCP-";
    private static final String STATUS_ISSUED = "ISSUED";
    private static final String STATUS_PARTIALLY_PAID = "PARTIALLY_PAID";
    private static final String STATUS_PAID = "PAID";
    private static final String STATUS_SUCCESS = "SUCCESS";

    private final SaasPaymentRepository repository;
    private final SaasInvoiceRepository invoiceRepository;
    private final SaasReceiptRepository receiptRepository;
    private final SaasInvoiceStatusTransitionPolicy transitionPolicy;
    private final NumberingService numberingService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public SaasPaymentService(SaasPaymentRepository repository,
                              SaasInvoiceRepository invoiceRepository,
                              SaasReceiptRepository receiptRepository,
                              SaasInvoiceStatusTransitionPolicy transitionPolicy,
                              NumberingService numberingService,
                              AuthorizationService authorizationService,
                              AuditService auditService) {
        this.repository = repository;
        this.invoiceRepository = invoiceRepository;
        this.receiptRepository = receiptRepository;
        this.transitionPolicy = transitionPolicy;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public SaasPaymentResponse create(UUID invoiceId, SaasPaymentRequest request) {
        authorizationService.requireAnyRole("SUPER_ADMIN", "COMPANY_ADMIN");
        SaasInvoice invoice = invoiceRepository.findForUpdate(invoiceId).orElseThrow(() ->
                new ResourceNotFoundException(INVOICE_NOT_FOUND_CODE, "SaaS invoice not found"));
        requireInvoiceAccess(invoice);
        if (!STATUS_ISSUED.equals(invoice.getStatus()) && !STATUS_PARTIALLY_PAID.equals(invoice.getStatus())) {
            throw new ConflictException("SAAS_INVOICE_NOT_PAYABLE",
                    "Payments are only allowed on issued invoices");
        }
        BigDecimal outstanding = invoice.getOutstandingAmount() == null
                ? BigDecimal.ZERO : invoice.getOutstandingAmount();
        if (request.amount() == null || request.amount().signum() <= 0 || request.amount().scale() > 4
                || request.amount().compareTo(outstanding) > 0) {
            throw new ConflictException("SAAS_PAYMENT_EXCEEDS_OUTSTANDING",
                    "Payment amount cannot exceed the outstanding amount");
        }

        Instant now = Instant.now();
        SaasPayment payment = new SaasPayment();
        payment.setSaasInvoiceId(invoice.getId());
        payment.setOrganizationId(invoice.getOrganizationId());
        payment.setAmount(request.amount());
        payment.setCurrencyCode(request.currencyCode());
        payment.setStatus(STATUS_SUCCESS);
        payment.setPaidAt(now);
        payment.setReferenceNumber(request.referenceNumber() == null || request.referenceNumber().isBlank()
                ? numberingService.next(SEQUENCE_PAYMENT, invoice.getOrganizationId(), invoice.getBranchId(),
                        PAYMENT_PREFIX)
                : request.referenceNumber());
        payment.setCreatedAt(now);
        payment.setUpdatedAt(now);
        SaasPayment saved = repository.save(payment);

        applyPaymentToInvoice(invoice, saved.getAmount(), now);
        issueReceipt(saved, invoice, now);

        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAAS_PAYMENT_CREATE", AUDIT_ENTITY_TYPE, saved.getId()));
        return SaasPaymentMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<SaasPaymentResponse> list(UUID companyId, UUID organizationId, String status,
                                                  int page, int size) {
        UUID filterCompany = resolveListCompanyFilter(companyId);
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "paidAt"));
        Page<SaasPayment> results = repository.search(filterCompany, organizationId, status, pageRequest);
        return PageResponse.from(results, SaasPaymentMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public List<SaasPaymentResponse> listByInvoice(UUID invoiceId) {
        authorizationService.requireAnyRole("SUPER_ADMIN", "COMPANY_ADMIN");
        SaasInvoice invoice = requireInvoice(invoiceId);
        requireInvoiceAccess(invoice);
        return repository.findBySaasInvoiceId(invoiceId).stream()
                .map(SaasPaymentMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public SaasPaymentResponse get(UUID paymentId) {
        authorizationService.requireAnyRole("SUPER_ADMIN", "COMPANY_ADMIN");
        SaasPayment payment = require(paymentId);
        SaasInvoice invoice = requireInvoice(payment.getSaasInvoiceId());
        requireInvoiceAccess(invoice);
        return SaasPaymentMapper.toResponse(payment);
    }

    private void applyPaymentToInvoice(SaasInvoice invoice, BigDecimal amount, Instant now) {
        BigDecimal paid = (invoice.getPaidAmount() == null ? BigDecimal.ZERO : invoice.getPaidAmount()).add(amount);
        BigDecimal grandTotal = invoice.getGrandTotal() == null ? BigDecimal.ZERO : invoice.getGrandTotal();
        BigDecimal outstanding = grandTotal.subtract(paid);
        if (outstanding.signum() < 0) {
            outstanding = BigDecimal.ZERO;
        }
        String requestedStatus = outstanding.signum() == 0 ? STATUS_PAID : STATUS_PARTIALLY_PAID;
        transitionPolicy.validate(invoice.getStatus(), requestedStatus);
        invoice.setPaidAmount(paid);
        invoice.setOutstandingAmount(outstanding);
        invoice.setStatus(requestedStatus);
        invoice.setUpdatedAt(now);
        invoiceRepository.save(invoice);
    }

    private void issueReceipt(SaasPayment payment, SaasInvoice invoice, Instant now) {
        if (receiptRepository.findBySaasPaymentId(payment.getId()).isPresent()) {
            return;
        }
        SaasReceipt receipt = new SaasReceipt();
        receipt.setSaasPaymentId(payment.getId());
        receipt.setReceiptNumber(numberingService.next(SEQUENCE_RECEIPT, invoice.getOrganizationId(),
                invoice.getBranchId(), RECEIPT_PREFIX));
        receipt.setIssuedAt(payment.getPaidAt() == null ? now : payment.getPaidAt());
        receipt.setCreatedAt(now);
        receiptRepository.save(receipt);
    }

    private void requireInvoiceAccess(SaasInvoice invoice) {
        var user = authorizationService.currentUser();
        if (!user.hasRole("SUPER_ADMIN")) {
            if (user.companyId() == null || invoice.getCompanyId() == null
                    || !invoice.getCompanyId().equals(user.companyId())) {
                throw new ResourceNotFoundException(INVOICE_NOT_FOUND_CODE, "SaaS invoice not found");
            }
        }
    }

    private UUID resolveListCompanyFilter(UUID requestedCompanyId) {
        var user = authorizationService.currentUser();
        if (user.hasRole("SUPER_ADMIN")) {
            return requestedCompanyId;
        }
        if (user.companyId() == null) {
            throw new com.hms.common.exception.AuthorizationException(
                    "COMPANY_CONTEXT_REQUIRED", "No company context is available");
        }
        return user.companyId();
    }

    private SaasInvoice requireInvoice(UUID id) {
        return invoiceRepository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(INVOICE_NOT_FOUND_CODE, "SaaS invoice not found"));
    }

    private SaasPayment require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "SaaS payment not found"));
    }
}

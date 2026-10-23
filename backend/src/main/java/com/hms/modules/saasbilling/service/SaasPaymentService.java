package com.hms.modules.saasbilling.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.saasbilling.dto.request.SaasPaymentRequest;
import com.hms.modules.saasbilling.dto.request.SaasPaymentWebhookRequest;
import com.hms.modules.saasbilling.dto.response.SaasPaymentResponse;
import com.hms.modules.saasbilling.entity.SaasInvoice;
import com.hms.modules.saasbilling.entity.SaasPayment;
import com.hms.modules.saasbilling.entity.SaasPaymentTransaction;
import com.hms.modules.saasbilling.entity.SaasReceipt;
import com.hms.modules.saasbilling.mapper.SaasPaymentMapper;
import com.hms.modules.saasbilling.repository.SaasInvoiceRepository;
import com.hms.modules.saasbilling.repository.SaasPaymentRepository;
import com.hms.modules.saasbilling.repository.SaasPaymentTransactionRepository;
import com.hms.modules.saasbilling.repository.SaasReceiptRepository;
import com.hms.modules.saasbilling.policy.SaasInvoiceStatusTransitionPolicy;
/**
 * SaaS payment capture against an issued invoice. Only SUPER_ADMIN and COMPANY_ADMIN may pay; the
 * payment amount is validated against the locked invoice outstanding balance.
 */
@Service
public class SaasPaymentService {

    private static final String INVOICE_NOT_FOUND_CODE = "SAAS_INVOICE_NOT_FOUND";
    private static final String PAYMENT_NOT_FOUND_CODE = "SAAS_PAYMENT_NOT_FOUND";
    private static final String TRANSACTION_NOT_FOUND_CODE = "SAAS_PAYMENT_TRANSACTION_NOT_FOUND";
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
    private static final String STATUS_FAILED = "FAILED";

    private final SaasPaymentRepository repository;
    private final SaasInvoiceRepository invoiceRepository;
    private final SaasReceiptRepository receiptRepository;
    private final SaasInvoiceStatusTransitionPolicy transitionPolicy;
    private final NumberingService numberingService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final SaasPaymentTransactionRepository transactionRepository;
    private final org.springframework.context.ApplicationEventPublisher eventPublisher;
    private final com.hms.modules.onboarding.repository.BranchOnboardingRepository onboardingRepository;

    public SaasPaymentService(SaasPaymentRepository repository,
                              SaasInvoiceRepository invoiceRepository,
                              SaasReceiptRepository receiptRepository,
                              SaasInvoiceStatusTransitionPolicy transitionPolicy,
                              NumberingService numberingService,
                              AuthorizationService authorizationService,
                              AuditService auditService,
                              SaasPaymentTransactionRepository transactionRepository,
                              org.springframework.context.ApplicationEventPublisher eventPublisher,
                              com.hms.modules.onboarding.repository.BranchOnboardingRepository onboardingRepository) {
        this.repository = repository;
        this.invoiceRepository = invoiceRepository;
        this.receiptRepository = receiptRepository;
        this.transitionPolicy = transitionPolicy;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.transactionRepository = transactionRepository;
        this.eventPublisher = eventPublisher;
        this.onboardingRepository = onboardingRepository;
    }

    @Transactional
    public SaasPaymentResponse create(UUID invoiceId, SaasPaymentRequest request) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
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
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(SaasPayment::getPaidAt)));
        Page<SaasPayment> results = repository.search(filterCompany, organizationId, status, pageRequest);
        return PageResponse.from(results, SaasPaymentMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public List<SaasPaymentResponse> listByInvoice(UUID invoiceId) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        SaasInvoice invoice = requireInvoice(invoiceId);
        requireInvoiceAccess(invoice);
        return repository.findBySaasInvoiceId(invoiceId).stream()
                .map(SaasPaymentMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public SaasPaymentResponse get(UUID paymentId) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        SaasPayment payment = require(paymentId);
        SaasInvoice invoice = requireInvoice(payment.getSaasInvoiceId());
        requireInvoiceAccess(invoice);
        return SaasPaymentMapper.toResponse(payment);
    }

    @Transactional
    public SaasPaymentResponse completeFromGateway(SaasPaymentWebhookRequest request) {
        if (request.status() == null || !java.util.Set.of("SUCCESS", "FAILED", "PENDING").contains(request.status())) {
            throw new com.hms.common.exception.BusinessValidationException("INVALID_GATEWAY_STATUS", "Unsupported payment callback status");
        }
        SaasPaymentTransaction transaction = transactionRepository.findByReferenceForUpdate(request.transactionReference())
                .orElseThrow(() -> new ResourceNotFoundException(TRANSACTION_NOT_FOUND_CODE, "Payment transaction not found"));
        if (!request.paymentId().equals(transaction.getSaasPaymentId())) {
            throw new ConflictException("PAYMENT_TRANSACTION_MISMATCH", "Payment transaction does not match the payment");
        }
        SaasPayment payment = repository.findForUpdate(request.paymentId()).orElseThrow(() ->
                new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "SaaS payment not found"));
        if (STATUS_SUCCESS.equals(payment.getStatus()) || STATUS_PAID.equals(payment.getStatus())) {
            return SaasPaymentMapper.toResponse(payment);
        }
        if (!"PENDING".equals(payment.getStatus()) || ("FAILED".equals(transaction.getStatus()) && !"FAILED".equals(request.status()))) {
            throw new ConflictException("INVALID_PAYMENT_STATE", "Payment callback cannot change this state");
        }
        if (payment.getAmount() == null || payment.getAmount().signum() <= 0 || transaction.getAmount() == null
                || transaction.getAmount().compareTo(payment.getAmount()) != 0) {
            throw new ConflictException("PAYMENT_AMOUNT_MISMATCH", "Payment attempt amount does not match the payment");
        }
        SaasInvoice invoice = invoiceRepository.findForUpdate(payment.getSaasInvoiceId()).orElseThrow(() ->
                new ResourceNotFoundException(INVOICE_NOT_FOUND_CODE, "SaaS invoice not found"));
        if (STATUS_SUCCESS.equals(request.status()) && onboardingRepository.findByInvoiceId(invoice.getId()).isPresent()) {
            throw new com.hms.common.exception.BusinessValidationException("MANUAL_ONBOARDING_PAYMENT_REVIEW_REQUIRED",
                    "Branch onboarding payments must be submitted for manual Super Admin verification");
        }
        transaction.setGatewayResponseCode(request.gatewayResponseCode());
        transaction.setGatewayRequestId(request.gatewayRequestId());
        transaction.setStatus(request.status());
        transaction.setUpdatedAt(Instant.now());
        if (!"PENDING".equals(request.status())) transaction.setCompletedAt(Instant.now());
        transactionRepository.save(transaction);
        if (!STATUS_SUCCESS.equals(request.status())) {
            if (STATUS_FAILED.equals(request.status())) {
                // Notify listeners (e.g. branch onboarding) that the linked payment failed.
                eventPublisher.publishEvent(new com.hms.modules.onboarding.event.PaymentVerifiedEvent(
                        payment.getId(), invoice.getId(), invoice.getOrganizationId(), STATUS_FAILED));
            }
            return SaasPaymentMapper.toResponse(payment);
        }
        if (!STATUS_ISSUED.equals(invoice.getStatus()) && !STATUS_PARTIALLY_PAID.equals(invoice.getStatus()) || invoice.getOutstandingAmount() == null
                || payment.getAmount().compareTo(invoice.getOutstandingAmount()) > 0) {
            throw new ConflictException("SAAS_PAYMENT_EXCEEDS_OUTSTANDING", "Payment cannot exceed the issued invoice's outstanding amount");
        }
        payment.setStatus(STATUS_SUCCESS);
        payment.setPaidAt(Instant.now());
        payment.setUpdatedAt(Instant.now());
        SaasPayment saved = repository.save(payment);
        applyPaymentToInvoice(invoice, saved.getAmount(), Instant.now());
        issueReceipt(saved, invoice, Instant.now());
        auditService.record(new AuditService.AuditEntry(AUDIT_MODULE, "SAAS_PAYMENT_WEBHOOK", AUDIT_ENTITY_TYPE,
                saved.getId(), null, invoice.getCompanyId(), invoice.getBranchId(), null, null, null));
        // Publish verified payment event so listeners (e.g. branch onboarding) can activate entitlements.
        eventPublisher.publishEvent(new com.hms.modules.onboarding.event.PaymentVerifiedEvent(
                saved.getId(), invoice.getId(), invoice.getOrganizationId(), STATUS_SUCCESS));
        return SaasPaymentMapper.toResponse(saved);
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

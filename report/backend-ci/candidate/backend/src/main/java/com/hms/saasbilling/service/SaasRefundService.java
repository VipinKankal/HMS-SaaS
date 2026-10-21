package com.hms.modules.saasbilling.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.saasbilling.dto.request.SaasRefundRequest;
import com.hms.modules.saasbilling.dto.response.SaasRefundResponse;
import com.hms.modules.saasbilling.entity.SaasInvoice;
import com.hms.modules.saasbilling.entity.SaasPayment;
import com.hms.modules.saasbilling.entity.SaasRefund;
import com.hms.modules.saasbilling.mapper.SaasRefundMapper;
import com.hms.modules.saasbilling.repository.SaasInvoiceRepository;
import com.hms.modules.saasbilling.repository.SaasPaymentRepository;
import com.hms.modules.saasbilling.repository.SaasRefundRepository;
/**
 * SaaS refund workflow: request against a captured SaaS payment, then approve and process. Access is
 * restricted to SUPER_ADMIN and COMPANY_ADMIN (with company scoping).
 */
@Service
public class SaasRefundService {

    private static final String REFUND_NOT_FOUND_CODE = "SAAS_REFUND_NOT_FOUND";
    private static final String PAYMENT_NOT_FOUND_CODE = "SAAS_PAYMENT_NOT_FOUND";
    private static final String AUDIT_MODULE = "SAAS_BILLING";
    private static final String AUDIT_ENTITY_TYPE = "SaasRefund";
    private static final String STATUS_REQUESTED = "REQUESTED";
    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_PROCESSED = "PROCESSED";

    private final SaasRefundRepository repository;
    private final SaasPaymentRepository paymentRepository;
    private final SaasInvoiceRepository invoiceRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public SaasRefundService(SaasRefundRepository repository,
                             SaasPaymentRepository paymentRepository,
                             SaasInvoiceRepository invoiceRepository,
                             AuthorizationService authorizationService,
                             AuditService auditService) {
        this.repository = repository;
        this.paymentRepository = paymentRepository;
        this.invoiceRepository = invoiceRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public SaasRefundResponse create(SaasRefundRequest request) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        SaasPayment payment = paymentRepository.findById(request.saasPaymentId()).orElseThrow(() ->
                new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "SaaS payment not found"));
        requirePaymentAccess(payment);
        BigDecimal amount = request.amount();
        BigDecimal paid = payment.getAmount() == null ? BigDecimal.ZERO : payment.getAmount();
        if (amount.compareTo(paid) > 0) {
            throw new ConflictException("SAAS_REFUND_EXCEEDS_PAYMENT",
                    "Refund amount cannot exceed the captured payment amount");
        }

        Instant now = Instant.now();
        SaasRefund refund = new SaasRefund();
        refund.setSaasPaymentId(payment.getId());
        refund.setAmount(amount);
        refund.setReason(request.reason());
        refund.setStatus(STATUS_REQUESTED);
        refund.setRequestedBy(authorizationService.currentUserId());
        refund.setCreatedAt(now);
        refund.setUpdatedAt(now);
        SaasRefund saved = repository.save(refund);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAAS_REFUND_REQUEST", AUDIT_ENTITY_TYPE, saved.getId()));
        return SaasRefundMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<SaasRefundResponse> list(UUID companyId, String status, int page, int size) {
        UUID filterCompany = resolveListCompanyFilter(companyId);
        Pageable pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(SaasRefund::getCreatedAt)));
        Page<SaasRefund> results = repository.search(filterCompany, blankToNull(status), pageable);
        return PageResponse.from(results, SaasRefundMapper::toResponse);
    }

    @Transactional
    public SaasRefundResponse approve(UUID refundId) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        SaasRefund refund = require(refundId);
        requireRefundAccess(refund);
        if (!STATUS_REQUESTED.equals(refund.getStatus())) {
            throw new ConflictException("SAAS_REFUND_NOT_APPROVABLE",
                    "Only a requested refund can be approved");
        }
        refund.setStatus(STATUS_APPROVED);
        refund.setApprovedBy(authorizationService.currentUserId());
        refund.setUpdatedAt(Instant.now());
        SaasRefund saved = repository.save(refund);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAAS_REFUND_APPROVE", AUDIT_ENTITY_TYPE, saved.getId()));
        return SaasRefundMapper.toResponse(saved);
    }

    @Transactional
    public SaasRefundResponse process(UUID refundId) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        SaasRefund refund = require(refundId);
        requireRefundAccess(refund);
        if (!STATUS_APPROVED.equals(refund.getStatus())) {
            throw new ConflictException("SAAS_REFUND_NOT_PROCESSABLE",
                    "Only an approved refund can be processed");
        }
        Instant now = Instant.now();
        refund.setStatus(STATUS_PROCESSED);
        refund.setProcessedAt(now);
        refund.setUpdatedAt(now);
        SaasRefund saved = repository.save(refund);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "SAAS_REFUND_PROCESS", AUDIT_ENTITY_TYPE, saved.getId()));
        return SaasRefundMapper.toResponse(saved);
    }

    private void requireRefundAccess(SaasRefund refund) {
        SaasPayment payment = paymentRepository.findById(refund.getSaasPaymentId()).orElseThrow(() ->
                new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "SaaS payment not found"));
        requirePaymentAccess(payment);
    }

    private void requirePaymentAccess(SaasPayment payment) {
        var user = authorizationService.currentUser();
        if (user.hasRole("SUPER_ADMIN")) {
            return;
        }
        SaasInvoice invoice = invoiceRepository.findById(payment.getSaasInvoiceId()).orElseThrow(() ->
                new ResourceNotFoundException("SAAS_INVOICE_NOT_FOUND", "SaaS invoice not found"));
        if (user.companyId() == null || invoice.getCompanyId() == null
                || !invoice.getCompanyId().equals(user.companyId())) {
            throw new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "SaaS payment not found");
        }
    }

    private UUID resolveListCompanyFilter(UUID requestedCompanyId) {
        var user = authorizationService.currentUser();
        if (user.hasRole("SUPER_ADMIN")) {
            return requestedCompanyId;
        }
        if (user.companyId() == null) {
            throw new AuthorizationException("COMPANY_CONTEXT_REQUIRED", "No company context is available");
        }
        return user.companyId();
    }

    private SaasRefund require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(REFUND_NOT_FOUND_CODE, "SaaS refund not found"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}

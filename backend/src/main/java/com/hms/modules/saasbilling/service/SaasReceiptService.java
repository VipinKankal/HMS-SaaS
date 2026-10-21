package com.hms.modules.saasbilling.service;

import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.saasbilling.dto.response.SaasReceiptResponse;
import com.hms.modules.saasbilling.entity.SaasInvoice;
import com.hms.modules.saasbilling.entity.SaasPayment;
import com.hms.modules.saasbilling.entity.SaasReceipt;
import com.hms.modules.saasbilling.mapper.SaasReceiptMapper;
import com.hms.modules.saasbilling.repository.SaasInvoiceRepository;
import com.hms.modules.saasbilling.repository.SaasPaymentRepository;
import com.hms.modules.saasbilling.repository.SaasReceiptRepository;
/**
 * Read-only access to SaaS receipts. Access is restricted to SUPER_ADMIN and COMPANY_ADMIN.
 */
@Service
public class SaasReceiptService {

    private static final String INVOICE_NOT_FOUND_CODE = "SAAS_INVOICE_NOT_FOUND";
    private static final String PAYMENT_NOT_FOUND_CODE = "SAAS_PAYMENT_NOT_FOUND";
    private static final String RECEIPT_NOT_FOUND_CODE = "SAAS_RECEIPT_NOT_FOUND";

    private final SaasReceiptRepository repository;
    private final SaasPaymentRepository paymentRepository;
    private final SaasInvoiceRepository invoiceRepository;
    private final AuthorizationService authorizationService;

    public SaasReceiptService(SaasReceiptRepository repository,
                              SaasPaymentRepository paymentRepository,
                              SaasInvoiceRepository invoiceRepository,
                              AuthorizationService authorizationService) {
        this.repository = repository;
        this.paymentRepository = paymentRepository;
        this.invoiceRepository = invoiceRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<SaasReceiptResponse> list(UUID companyId, int page, int size) {
        UUID filterCompany = resolveListCompanyFilter(companyId);
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(SaasReceipt::getIssuedAt)));
        var results = repository.search(filterCompany, pageRequest);
        return PageResponse.from(results, SaasReceiptMapper::toResponse);
    }

    private UUID resolveListCompanyFilter(UUID requestedCompanyId) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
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

    @Transactional(readOnly = true)
    public List<SaasReceiptResponse> listByInvoice(UUID invoiceId) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        SaasInvoice invoice = requireInvoice(invoiceId);
        requireInvoiceAccess(invoice);
        List<UUID> paymentIds = paymentRepository.findBySaasInvoiceId(invoiceId).stream()
                .map(value -> value.getId()).toList();
        if (paymentIds.isEmpty()) {
            return List.of();
        }
        return repository.findBySaasPaymentIdIn(paymentIds).stream()
                .map(SaasReceiptMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public SaasReceiptResponse get(UUID id) {
        authorizationService.requireAnyRole("SUPER_ADMIN");
        SaasReceipt receipt = repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(RECEIPT_NOT_FOUND_CODE, "SaaS receipt not found"));
        SaasPayment payment = paymentRepository.findById(receipt.getSaasPaymentId()).orElseThrow(() ->
                new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "SaaS payment not found"));
        SaasInvoice invoice = requireInvoice(payment.getSaasInvoiceId());
        requireInvoiceAccess(invoice);
        return SaasReceiptMapper.toResponse(receipt);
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

    private SaasInvoice requireInvoice(UUID id) {
        return invoiceRepository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(INVOICE_NOT_FOUND_CODE, "SaaS invoice not found"));
    }
}

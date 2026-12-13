package com.hms.modules.patientbilling.service;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.modules.patientbilling.dto.request.PatientPaymentTransactionRequest;
import com.hms.modules.patientbilling.dto.response.PatientPaymentTransactionResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientPayment;
import com.hms.modules.patientbilling.entity.PatientPaymentTransaction;
import com.hms.modules.patientbilling.mapper.PatientPaymentTransactionMapper;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentTransactionRepository;
@Service
public class PatientPaymentTransactionService {

    private static final String PAYMENT_NOT_FOUND_CODE = "PATIENT_PAYMENT_NOT_FOUND";
    private static final String PERMISSION_CREATE = "PATIENT_PAYMENT_CREATE";
    private static final String PERMISSION_VIEW = "PATIENT_PAYMENT_VIEW";
    private static final String AUDIT_MODULE = "BILLING";
    private static final String AUDIT_ENTITY_TYPE = "PatientPaymentTransaction";
    private static final String STATUS_PENDING = "PENDING";

    private final PatientPaymentTransactionRepository repository;
    private final PatientPaymentRepository paymentRepository;
    private final PatientBillRepository billRepository;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public PatientPaymentTransactionService(PatientPaymentTransactionRepository repository,
                                            PatientPaymentRepository paymentRepository,
                                            PatientBillRepository billRepository,
                                            AuthorizationService authorizationService,
                                            AuditService auditService) {
        this.repository = repository;
        this.paymentRepository = paymentRepository;
        this.billRepository = billRepository;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Transactional
    public PatientPaymentTransactionResponse create(UUID paymentId, PatientPaymentTransactionRequest request) {
        authorizationService.requirePermission(PERMISSION_CREATE);
        PatientPayment payment = requirePaymentInScope(paymentId);
        if (request.amount() != null && request.amount().compareTo(payment.getAmount()) > 0) {
            throw new ConflictException("PATIENT_PAYMENT_TRANSACTION_AMOUNT_INVALID",
                    "Transaction amount cannot exceed the payment amount");
        }
        PatientPaymentTransaction transaction = new PatientPaymentTransaction();
        transaction.setPatientPaymentId(paymentId);
        transaction.setGatewayName(request.gatewayName());
        transaction.setTransactionReference(request.transactionReference());
        transaction.setGatewayRequestId(request.gatewayRequestId());
        transaction.setAmount(request.amount() == null ? payment.getAmount() : request.amount());
        transaction.setStatus(STATUS_PENDING);
        transaction.setInitiatedAt(Instant.now());
        Instant now = Instant.now();
        transaction.setCreatedAt(now);
        transaction.setUpdatedAt(now);
        PatientPaymentTransaction saved = repository.save(transaction);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "PATIENT_PAYMENT_TRANSACTION_CREATE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(payment.getPatientId()));
        return PatientPaymentTransactionMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<PatientPaymentTransactionResponse> listByPayment(UUID paymentId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        requirePaymentInScope(paymentId);
        return repository.findByPatientPaymentId(paymentId).stream()
                .map(PatientPaymentTransactionMapper::toResponse).toList();
    }

    private PatientPayment requirePaymentInScope(UUID paymentId) {
        PatientPayment payment = requirePayment(paymentId);
        PatientBill bill = requireBill(payment.getPatientBillId());
        authorizationService.requireOrganizationMatch(bill.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(bill.getBranchId())) {
            throw new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "Patient payment not found");
        }
        return payment;
    }

    private PatientPayment requirePayment(UUID id) {
        return paymentRepository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "Patient payment not found"));
    }

    private PatientBill requireBill(UUID id) {
        return billRepository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException("PATIENT_BILL_NOT_FOUND", "Patient bill not found"));
    }
}
package com.hms.modules.patientbilling.service;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.patientbilling.dto.request.PatientRefundRequest;
import com.hms.modules.patientbilling.dto.response.PatientRefundResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientPayment;
import com.hms.modules.patientbilling.entity.PatientRefund;
import com.hms.modules.patientbilling.entity.RefundMethod;
import com.hms.modules.patientbilling.mapper.PatientRefundMapper;
import com.hms.modules.patientbilling.policy.PatientRefundStatusTransitionPolicy;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentRepository;
import com.hms.modules.patientbilling.repository.PatientRefundRepository;
import com.hms.modules.patientbilling.repository.RefundMethodRepository;
@Service
public class PatientRefundService {
    private final com.hms.modules.ipd.service.IpdBillPolicy ipdPolicy;

    private static final String PAYMENT_NOT_FOUND_CODE = "PATIENT_PAYMENT_NOT_FOUND";
    private static final String BILL_NOT_FOUND_CODE = "PATIENT_BILL_NOT_FOUND";
    private static final String REFUND_NOT_FOUND_CODE = "PATIENT_REFUND_NOT_FOUND";
    private static final String METHOD_NOT_FOUND_CODE = "REFUND_METHOD_NOT_FOUND";
    private static final String PERMISSION_REQUEST = "PATIENT_REFUND_REQUEST";
    private static final String PERMISSION_APPROVE = "PATIENT_REFUND_APPROVE";
    private static final String PERMISSION_PROCESS = "PATIENT_REFUND_PROCESS";
    private static final String AUDIT_MODULE = "BILLING";
    private static final String AUDIT_ENTITY_TYPE = "PatientRefund";
    private static final String STATUS_REQUESTED = "REQUESTED";
    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_PROCESSED = "PROCESSED";
    private static final Set<String> COMMITTED_STATUSES = Set.of(STATUS_APPROVED, STATUS_PROCESSED);

    private final PatientRefundRepository repository;
    private final PatientPaymentRepository paymentRepository;
    private final PatientBillRepository billRepository;
    private final RefundMethodRepository refundMethodRepository;
    private final PatientRefundStatusTransitionPolicy transitionPolicy;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;

    public PatientRefundService(PatientRefundRepository repository,
                                PatientPaymentRepository paymentRepository,
                                PatientBillRepository billRepository,
                                RefundMethodRepository refundMethodRepository,
                                PatientRefundStatusTransitionPolicy transitionPolicy,
                                AuthorizationService authorizationService,
                                AuditService auditService,com.hms.modules.ipd.service.IpdBillPolicy ipdPolicy) {
        this.repository = repository;
        this.paymentRepository = paymentRepository;
        this.billRepository = billRepository;
        this.refundMethodRepository = refundMethodRepository;
        this.transitionPolicy = transitionPolicy;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.ipdPolicy = ipdPolicy;
    }

    @Transactional
    public PatientRefundResponse request(PatientRefundRequest request) {
        authorizationService.requirePermission(PERMISSION_REQUEST);
        PatientPayment payment = requirePaymentForUpdate(request.patientPaymentId());
        requireOrgMatch(payment);
        requireSuccessfulPayment(payment);
        RefundMethod method = refundMethodRepository.findById(request.refundMethodId()).orElseThrow(() ->
                new ResourceNotFoundException(METHOD_NOT_FOUND_CODE, "Refund method not found"));
        authorizationService.requireOrganizationMatch(method.getOrganizationId());

        BigDecimal committed = repository.findByPatientPaymentId(payment.getId()).stream()
                .filter(r -> COMMITTED_STATUSES.contains(r.getStatus()))
                .map(r -> r.getAmount() == null ? BigDecimal.ZERO : r.getAmount())
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        BigDecimal maxRefundable = payment.getAmount().subtract(committed);
        if (request.amount() == null || request.amount().signum() <= 0 || request.amount().scale() > 4
                || request.amount().compareTo(maxRefundable) > 0) {
            throw new ConflictException("PATIENT_REFUND_EXCEEDS_LIMIT",
                    "Refund amount exceeds the refundable amount for this payment");
        }

        PatientRefund refund = new PatientRefund();
        refund.setPatientPaymentId(payment.getId());
        refund.setRefundMethodId(request.refundMethodId());
        refund.setAmount(request.amount());
        refund.setReason(request.reason());
        refund.setStatus(STATUS_REQUESTED);
        refund.setRequestedBy(authorizationService.currentUserId());
        Instant now = Instant.now();
        refund.setCreatedAt(now);
        refund.setUpdatedAt(now);
        PatientRefund saved = repository.save(refund);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "PATIENT_REFUND_REQUEST", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(payment.getPatientId()));
        return PatientRefundMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientRefundResponse> list(UUID patientId, String status, int page, int size) {
        authorizationService.requirePermission("PATIENT_REFUND_VIEW");
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(PatientRefund::getCreatedAt)));
        Page<PatientRefund> results = repository.search(patientId, status, branchId, pageRequest);
        return PageResponse.from(results, PatientRefundMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PatientRefundResponse get(UUID id) {
        authorizationService.requirePermission("PATIENT_REFUND_VIEW");
        PatientRefund refund = require(id);
        requireOrgMatch(requirePayment(refund.getPatientPaymentId()));
        return PatientRefundMapper.toResponse(refund);
    }

    @Transactional
    public PatientRefundResponse approve(UUID id) {
        authorizationService.requirePermission(PERMISSION_APPROVE);
        PatientRefund refund = requireForUpdate(id);
        PatientPayment payment = requirePaymentForUpdate(refund.getPatientPaymentId());
        requireOrgMatch(payment);
        transitionPolicy.validate(refund.getStatus(), STATUS_APPROVED);
        validateRefundable(payment, refund);
        refund.setStatus(STATUS_APPROVED);
        refund.setApprovedBy(authorizationService.currentUserId());
        refund.setUpdatedAt(Instant.now());
        PatientRefund saved = repository.save(refund);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "PATIENT_REFUND_APPROVE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(payment.getPatientId()));
        return PatientRefundMapper.toResponse(saved);
    }

    @Transactional
    public PatientRefundResponse process(UUID id) {
        authorizationService.requirePermission(PERMISSION_PROCESS);
        PatientRefund refund = requireForUpdate(id);
        PatientPayment payment = requirePaymentForUpdate(refund.getPatientPaymentId());
        requireOrgMatch(payment);
        transitionPolicy.validate(refund.getStatus(), STATUS_PROCESSED);
        validateRefundable(payment, refund);
        refund.setStatus(STATUS_PROCESSED);
        refund.setProcessedAt(Instant.now());
        refund.setUpdatedAt(Instant.now());
        PatientRefund saved = repository.save(refund);
        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "PATIENT_REFUND_PROCESS", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(payment.getPatientId()));
        if(ipdPolicy.isIpdBill(payment.getPatientBillId())) {
            PatientBill bill=billRepository.findForUpdate(payment.getPatientBillId()).orElseThrow(() ->
                new ResourceNotFoundException(BILL_NOT_FOUND_CODE,"Patient bill not found"));
            bill.setOutstandingAmount(bill.getOutstandingAmount().add(saved.getAmount()));
            bill.setUpdatedAt(Instant.now());billRepository.save(bill);
        }
        return PatientRefundMapper.toResponse(saved);
    }

    private void validateRefundable(PatientPayment payment, PatientRefund refund) {
        requireSuccessfulPayment(payment);
        BigDecimal committed = repository.findByPatientPaymentId(payment.getId()).stream()
                .filter(r -> !r.getId().equals(refund.getId()) && COMMITTED_STATUSES.contains(r.getStatus()))
                .map(value -> value.getAmount()).reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        if (refund.getAmount() == null || refund.getAmount().signum() <= 0 || refund.getAmount().scale() > 4
                || payment.getAmount() == null || refund.getAmount().add(committed).compareTo(payment.getAmount()) > 0) {
            throw new ConflictException("PATIENT_REFUND_EXCEEDS_LIMIT", "Refund amount exceeds the refundable amount for this payment");
        }
    }

    private void requireSuccessfulPayment(PatientPayment payment) {
        if (( !"SUCCESS".equals(payment.getStatus()) && !"COMPLETED".equals(payment.getStatus()))
                || payment.getAmount() == null || payment.getAmount().signum() <= 0) {
            throw new ConflictException("PATIENT_REFUND_PAYMENT_UNPAID", "Only successful payments can be refunded");
        }
    }

    private PatientRefund requireForUpdate(UUID id) {
        return repository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(REFUND_NOT_FOUND_CODE, "Patient refund not found"));
    }

    private PatientPayment requirePaymentForUpdate(UUID id) {
        return paymentRepository.findForUpdate(id).orElseThrow(() ->
                new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "Patient payment not found"));
    }

    private void requireOrgMatch(PatientPayment payment) {
        PatientBill bill = billRepository.findById(payment.getPatientBillId()).orElseThrow(() ->
                new ResourceNotFoundException(BILL_NOT_FOUND_CODE, "Patient bill not found"));
        authorizationService.requireOrganizationMatch(bill.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(bill.getBranchId())) {
            throw new ResourceNotFoundException(REFUND_NOT_FOUND_CODE, "Patient refund not found");
        }
    }

    private PatientPayment requirePayment(UUID id) {
        return paymentRepository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "Patient payment not found"));
    }

    private PatientRefund require(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException(REFUND_NOT_FOUND_CODE, "Patient refund not found"));
    }
}

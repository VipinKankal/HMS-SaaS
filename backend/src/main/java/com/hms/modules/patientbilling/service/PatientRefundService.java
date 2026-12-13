package com.hms.modules.patientbilling.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.patientbilling.dto.request.PatientRefundRequest;
import com.hms.modules.patientbilling.dto.request.PatientRefundExecutionRequest;
import com.hms.modules.patientbilling.dto.response.PatientRefundResponse;
import com.hms.modules.patientbilling.dto.response.PatientRefundReceiptResponse;
import com.hms.modules.patientbilling.dto.response.ConsultationRefundReportResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientPayment;
import com.hms.modules.patientbilling.entity.PatientRefund;
import com.hms.modules.patientbilling.entity.PatientRefundReceipt;
import com.hms.modules.patientbilling.entity.RefundMethod;
import com.hms.modules.patientbilling.mapper.PatientRefundMapper;
import com.hms.modules.patientbilling.policy.PatientRefundStatusTransitionPolicy;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentRepository;
import com.hms.modules.patientbilling.repository.PatientRefundRepository;
import com.hms.modules.patientbilling.repository.PatientRefundReceiptRepository;
import com.hms.modules.patientbilling.repository.RefundMethodRepository;
import com.hms.modules.opd.service.NumberingService;

@Service
public class PatientRefundService {
    private final com.hms.modules.ipd.service.IpdBillPolicy ipdPolicy;

    private static final String PAYMENT_NOT_FOUND_CODE = "PATIENT_PAYMENT_NOT_FOUND";
    private static final String BILL_NOT_FOUND_CODE = "PATIENT_BILL_NOT_FOUND";
    private static final String REFUND_NOT_FOUND_CODE = "PATIENT_REFUND_NOT_FOUND";
    private static final String METHOD_NOT_FOUND_CODE = "REFUND_METHOD_NOT_FOUND";
    private static final String PERMISSION_VIEW = "PATIENT_REFUND_VIEW";
    private static final String PERMISSION_REQUEST = "PATIENT_REFUND_REQUEST";
    private static final String PERMISSION_APPROVE = "PATIENT_REFUND_APPROVE";
    private static final String PERMISSION_PROCESS = "PATIENT_REFUND_PROCESS";
    private static final String NON_CONSULTATION_PERMISSION_PREFIX = "PATIENT_REFUND_NON_CONSULTATION_";
    private static final String AUDIT_MODULE = "BILLING";
    private static final String AUDIT_ENTITY_TYPE = "PatientRefund";
    private static final String STATUS_REQUESTED = "REQUESTED";
    private static final String STATUS_APPROVED = "APPROVED";
    private static final String STATUS_PROCESSED = "PROCESSED";
    private static final Set<String> COMMITTED_STATUSES = Set.of(STATUS_APPROVED, STATUS_PROCESSED);
    private static final Set<String> EXECUTION_METHODS = Set.of("CASH", "UPI", "CARD", "BANK_TRANSFER");

    private final PatientRefundRepository repository;
    private final PatientPaymentRepository paymentRepository;
    private final PatientBillRepository billRepository;
    private final RefundMethodRepository refundMethodRepository;
    private final PatientRefundStatusTransitionPolicy transitionPolicy;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final PatientRefundReceiptRepository receiptRepository;
    private final NumberingService numberingService;
    private final JdbcTemplate jdbc;

    public PatientRefundService(PatientRefundRepository repository,
            PatientPaymentRepository paymentRepository,
            PatientBillRepository billRepository,
            PatientRefundReceiptRepository receiptRepository,
            RefundMethodRepository refundMethodRepository,
            PatientRefundStatusTransitionPolicy transitionPolicy,
            AuthorizationService authorizationService,
            AuditService auditService,
            NumberingService numberingService,
            JdbcTemplate jdbc,
            com.hms.modules.ipd.service.IpdBillPolicy ipdPolicy) {
        this.repository = repository;
        this.paymentRepository = paymentRepository;
        this.billRepository = billRepository;
        this.receiptRepository = receiptRepository;
        this.refundMethodRepository = refundMethodRepository;
        this.transitionPolicy = transitionPolicy;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.numberingService = numberingService;
        this.jdbc = jdbc;
        this.ipdPolicy = ipdPolicy;
    }

    @Transactional
    public PatientRefundResponse request(PatientRefundRequest request) {
        requireAnyRefundPermission("REQUEST");
        PatientPayment payment = requirePaymentForUpdate(request.patientPaymentId());
        PatientBill bill = requireOrgMatch(payment);
        requireRefundPermission(bill, "REQUEST");
        requireSuccessfulPayment(payment);
        RefundMethod method = refundMethodRepository.findById(request.refundMethodId())
                .orElseThrow(() -> new ResourceNotFoundException(METHOD_NOT_FOUND_CODE, "Refund method not found"));
        authorizationService.requireOrganizationMatch(method.getOrganizationId());
        if (!"ACTIVE".equalsIgnoreCase(method.getStatus())) {
            throw new ConflictException("REFUND_METHOD_INACTIVE", "The selected refund method is inactive");
        }
        if (!bill.getOrganizationId().equals(method.getOrganizationId())) {
            throw new ResourceNotFoundException(METHOD_NOT_FOUND_CODE, "Refund method not found");
        }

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
        refund.setPatientBillId(bill.getId());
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
    public void authorizeRequest(PatientRefundRequest request) {
        requireAnyRefundPermission("REQUEST");
        PatientBill bill = requireOrgMatch(requirePayment(request.patientPaymentId()));
        requireRefundPermission(bill, "REQUEST");
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientRefundResponse> list(UUID patientId, String status, int page, int size) {
        authorizationService.requireAnyPermission(PERMISSION_VIEW, nonConsultationPermission("VIEW"));
        boolean includeConsultation = authorizationService.hasPermission(PERMISSION_VIEW);
        boolean includeNonConsultation = authorizationService.hasPermission(nonConsultationPermission("VIEW"));
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<PatientRefund> results = repository.search(
                patientId, status, organizationId, branchId,
                includeConsultation, includeNonConsultation, pageRequest);
        return PageResponse.from(results, PatientRefundMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PatientRefundResponse get(UUID id) {
        authorizationService.requireAnyPermission(PERMISSION_VIEW, nonConsultationPermission("VIEW"));
        PatientRefund refund = require(id);
        PatientBill bill = requireOrgMatch(requirePayment(refund.getPatientPaymentId()));
        requireRefundPermission(bill, "VIEW");
        return PatientRefundMapper.toResponse(refund);
    }

    @Transactional(readOnly = true)
    public PageResponse<ConsultationRefundReportResponse> consultationReport(int page, int size) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Long total = jdbc.queryForObject("""
                select count(*)
                from patient_refunds r
                join patient_bills b on b.id = r.patient_bill_id
                where b.organization_id = ? and b.branch_id = ? and b.appointment_id is not null
                """, Long.class, organizationId, branchId);
        List<ConsultationRefundReportResponse> rows = jdbc.query("""
                select r.id refund_id, r.status, r.amount refund_amount, pay.currency_code, r.reason,
                       b.branch_id, br.name branch_name,
                       concat_ws(' ', p.first_name, p.middle_name, p.last_name) patient_name,
                       p.uhid patient_uhid, a.appointment_number, a.scheduled_start_at appointment_at,
                       pay.id payment_id, pay.amount payment_amount,
                       coalesce(pm.name, pm.code, 'Unknown') payment_method,
                       case when pay.reference_number like 'PAY-%' then null
                            else pay.reference_number end payment_reference,
                       pay.paid_at,
                       original_receipt.receipt_number original_receipt_number,
                       coalesce(rm.name, rm.code, 'Unknown') refund_method,
                       r.created_at requested_at,
                       coalesce(nullif(concat_ws(' ', nullif(trim(requester.first_name), ''),
                           nullif(trim(requester.last_name), '')), ''), requester.email, r.requested_by::text)
                           requested_by,
                       r.approved_at,
                       coalesce(nullif(concat_ws(' ', nullif(trim(approver.first_name), ''),
                           nullif(trim(approver.last_name), '')), ''), approver.email, r.approved_by::text)
                           approved_by,
                       r.processed_at,
                       coalesce(nullif(concat_ws(' ', nullif(trim(processor.first_name), ''),
                           nullif(trim(processor.last_name), '')), ''), processor.email, r.processed_by::text)
                           processed_by,
                       r.execution_method, r.executed_amount, r.execution_reference, r.execution_notes,
                       refund_receipt.receipt_number refund_receipt_number
                from patient_refunds r
                join patient_payments pay on pay.id = r.patient_payment_id
                join patient_bills b on b.id = r.patient_bill_id
                join branches br on br.id = b.branch_id and br.organization_id = b.organization_id
                join patients p on p.id = b.patient_id
                join appointments a on a.id = b.appointment_id
                    and a.organization_id = b.organization_id
                    and a.branch_id = b.branch_id
                    and a.patient_id = b.patient_id
                left join payment_methods pm on pm.id = pay.payment_method_id
                left join refund_methods rm on rm.id = r.refund_method_id
                left join users requester on requester.id = r.requested_by
                left join users approver on approver.id = r.approved_by
                left join users processor on processor.id = r.processed_by
                left join lateral (
                    select receipt_number
                    from patient_receipts
                    where patient_payment_id = pay.id
                    order by issued_at desc nulls last, created_at desc, id desc
                    limit 1
                ) original_receipt on true
                left join patient_refund_receipts refund_receipt
                    on refund_receipt.patient_refund_id = r.id
                    and refund_receipt.organization_id = b.organization_id
                    and refund_receipt.branch_id = b.branch_id
                where b.organization_id = ? and b.branch_id = ? and b.appointment_id is not null
                order by r.created_at desc nulls last, r.id desc
                limit ? offset ?
                """, (resultSet, rowNumber) -> new ConsultationRefundReportResponse(
                resultSet.getObject("refund_id", UUID.class),
                resultSet.getString("status"),
                resultSet.getBigDecimal("refund_amount"),
                resultSet.getString("currency_code"),
                resultSet.getString("reason"),
                resultSet.getObject("branch_id", UUID.class),
                resultSet.getString("branch_name"),
                resultSet.getString("patient_name"),
                resultSet.getString("patient_uhid"),
                resultSet.getString("appointment_number"),
                instant(resultSet, "appointment_at"),
                resultSet.getObject("payment_id", UUID.class),
                resultSet.getBigDecimal("payment_amount"),
                resultSet.getString("payment_method"),
                resultSet.getString("payment_reference"),
                instant(resultSet, "paid_at"),
                resultSet.getString("original_receipt_number"),
                resultSet.getString("refund_method"),
                instant(resultSet, "requested_at"),
                resultSet.getString("requested_by"),
                instant(resultSet, "approved_at"),
                resultSet.getString("approved_by"),
                instant(resultSet, "processed_at"),
                resultSet.getString("processed_by"),
                resultSet.getString("execution_method"),
                resultSet.getBigDecimal("executed_amount"),
                resultSet.getString("execution_reference"),
                resultSet.getString("execution_notes"),
                resultSet.getString("refund_receipt_number")),
                organizationId, branchId, pageRequest.getPageSize(), pageRequest.getOffset());
        int totalPages = (int) Math.ceil((double) total / pageRequest.getPageSize());
        return PageResponse.of(rows, pageRequest.getPageNumber(), pageRequest.getPageSize(), total, totalPages);
    }

    @Transactional
    public PatientRefundResponse approve(UUID id) {
        authorizationService.requireAnyPermission(PERMISSION_APPROVE, nonConsultationPermission("APPROVE"));
        PatientRefund refund = requireForUpdate(id);
        PatientPayment payment = requirePaymentForUpdate(refund.getPatientPaymentId());
        PatientBill bill = requireOrgMatch(payment);
        requireRefundPermission(bill, "APPROVE");
        transitionPolicy.validate(refund.getStatus(), STATUS_APPROVED);
        validateRefundable(payment, refund);
        refund.setStatus(STATUS_APPROVED);
        Instant approvedAt = Instant.now();
        refund.setApprovedBy(authorizationService.currentUserId());
        refund.setApprovedAt(approvedAt);
        refund.setUpdatedAt(approvedAt);
        PatientRefund saved = repository.save(refund);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_REFUND_APPROVE", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(payment.getPatientId())
                .withSnapshot(STATUS_REQUESTED, STATUS_APPROVED));
        return PatientRefundMapper.toResponse(saved);
    }

    @Transactional
    public PatientRefundResponse process(UUID id, PatientRefundExecutionRequest execution) {
        requireAnyRefundPermission("PROCESS");
        PatientRefund refund = requireForUpdate(id);
        PatientPayment payment = requirePaymentForUpdate(refund.getPatientPaymentId());
        PatientBill bill = requireOrgMatch(payment);
        requireRefundPermission(bill, "PROCESS");
        transitionPolicy.validate(refund.getStatus(), STATUS_PROCESSED);
        validateRefundable(payment, refund);
        validateExecution(refund, execution);
        String executionMethod = execution.executionMethod().trim().toUpperCase(Locale.ROOT);
        String executionReference = blankToNull(execution.executionReference());
        Instant processedAt = execution.executedAt();
        UUID processedBy = authorizationService.currentUserId();
        refund.setStatus(STATUS_PROCESSED);
        refund.setProcessedAt(processedAt);
        refund.setExecutionMethod(executionMethod);
        refund.setExecutedAmount(execution.executedAmount());
        refund.setExecutionReference(executionReference);
        refund.setExecutionNotes(blankToNull(execution.executionNotes()));
        refund.setProcessedBy(processedBy);
        refund.setUpdatedAt(Instant.now());
        PatientRefund saved = repository.saveAndFlush(refund);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_REFUND_PROCESS", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(payment.getPatientId())
                .withSnapshot(STATUS_APPROVED, refundExecutionAuditSnapshot(
                        executionMethod, execution.executedAmount(), processedAt, processedBy)));
        if (ipdPolicy.isIpdBill(payment.getPatientBillId())) {
            PatientBill ipdBill = billRepository.findForUpdate(payment.getPatientBillId())
                    .orElseThrow(() -> new ResourceNotFoundException(BILL_NOT_FOUND_CODE, "Patient bill not found"));
            ipdBill.setOutstandingAmount(ipdBill.getOutstandingAmount().add(saved.getAmount()));
            ipdBill.setUpdatedAt(Instant.now());
            billRepository.save(ipdBill);
        } else if (bill.getAppointmentId() != null) {
            PatientRefundReceipt receipt = new PatientRefundReceipt();
            receipt.setPatientRefundId(saved.getId());
            receipt.setPatientBillId(bill.getId());
            receipt.setOrganizationId(bill.getOrganizationId());
            receipt.setBranchId(bill.getBranchId());
            receipt.setReceiptNumber(numberingService.next(
                    "PATIENT_REFUND_RECEIPT", bill.getOrganizationId(), bill.getBranchId(), "RFR-"));
            receipt.setProcessedBy(processedBy);
            receipt.setIssuedAt(saved.getProcessedAt());
            receipt.setCreatedAt(Instant.now());
            receiptRepository.save(receipt);
        }
        return PatientRefundMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public void authorizeProcessing(UUID id) {
        requireAnyRefundPermission("PROCESS");
        PatientRefund refund = require(id);
        PatientBill bill = requireOrgMatch(requirePayment(refund.getPatientPaymentId()));
        requireRefundPermission(bill, "PROCESS");
    }

    @Transactional
    public PatientRefundResponse process(UUID id) {
        requireAnyRefundPermission("PROCESS");
        PatientRefund refund = requireForUpdate(id);
        PatientPayment payment = requirePaymentForUpdate(refund.getPatientPaymentId());
        PatientBill bill = requireOrgMatch(payment);
        requireRefundPermission(bill, "PROCESS");
        if (!ipdPolicy.isIpdBill(payment.getPatientBillId())) {
            throw new ConflictException("PATIENT_REFUND_EXECUTION_REQUIRED",
                    "Manual execution details are required to process a consultation refund");
        }
        transitionPolicy.validate(refund.getStatus(), STATUS_PROCESSED);
        validateRefundable(payment, refund);
        refund.setStatus(STATUS_PROCESSED);
        refund.setProcessedAt(Instant.now());
        refund.setUpdatedAt(Instant.now());
        PatientRefund saved = repository.save(refund);
        auditService.record(AuditService.AuditEntry.of(
                AUDIT_MODULE, "PATIENT_REFUND_PROCESS", AUDIT_ENTITY_TYPE, saved.getId())
                .withPatient(payment.getPatientId())
                .withSnapshot(STATUS_APPROVED, STATUS_PROCESSED));
        PatientBill ipdBill = billRepository.findForUpdate(payment.getPatientBillId())
                .orElseThrow(() -> new ResourceNotFoundException(BILL_NOT_FOUND_CODE, "Patient bill not found"));
        ipdBill.setOutstandingAmount(ipdBill.getOutstandingAmount().add(saved.getAmount()));
        ipdBill.setUpdatedAt(Instant.now());
        billRepository.save(ipdBill);
        return PatientRefundMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PatientRefundReceiptResponse receipt(UUID refundId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        PatientRefund refund = require(refundId);
        if (!STATUS_PROCESSED.equals(refund.getStatus())) {
            throw new ConflictException("PATIENT_REFUND_RECEIPT_NOT_AVAILABLE",
                    "A refund receipt is available only after processing");
        }
        PatientPayment payment = requirePayment(refund.getPatientPaymentId());
        PatientBill bill = requireOrgMatch(payment);
        if (bill.getAppointmentId() == null || ipdPolicy.isIpdBill(bill.getId())) {
            throw new ResourceNotFoundException("PATIENT_REFUND_RECEIPT_NOT_FOUND", "Refund receipt not found");
        }
        PatientRefundReceipt receipt = receiptRepository.findByPatientRefundId(refundId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "PATIENT_REFUND_RECEIPT_NOT_FOUND", "Refund receipt not found"));
        authorizationService.requireOrganizationMatch(receipt.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(receipt.getBranchId())) {
            throw new ResourceNotFoundException("PATIENT_REFUND_RECEIPT_NOT_FOUND", "Refund receipt not found");
        }

        return jdbc.query("""
                select r.id refund_id,
                       o.name hospital_name, o.legal_name hospital_legal_name,
                       o.registration_number hospital_registration_number,
                       coalesce(nullif(trim(br.phone), ''), o.phone) hospital_phone,
                       coalesce(nullif(trim(br.email), ''), o.email) hospital_email,
                       coalesce(
                           nullif(concat_ws(', ', nullif(trim(br.address_line1), ''),
                               nullif(trim(br.address_line2), ''), nullif(trim(br.city), ''),
                               nullif(trim(br.state), ''), nullif(trim(br.country), ''),
                               nullif(trim(br.postal_code), '')), ''),
                           nullif(concat_ws(', ', nullif(trim(o.address_line1), ''),
                               nullif(trim(o.address_line2), ''), nullif(trim(o.city), ''),
                               nullif(trim(o.state), ''), nullif(trim(o.country), ''),
                               nullif(trim(o.postal_code), '')), '')) hospital_address,
                       br.name branch_name, br.phone branch_phone, br.timezone branch_timezone,
                       nullif(concat_ws(', ', nullif(trim(br.address_line1), ''),
                           nullif(trim(br.address_line2), ''), nullif(trim(br.city), ''),
                           nullif(trim(br.state), ''), nullif(trim(br.country), ''),
                           nullif(trim(br.postal_code), '')), '') branch_address,
                       hs.logo_url hospital_logo_url, a.consultation_fee_snapshot consultation_fee,
                       d.name department_name, concat_ws(' ', doctor.first_name, doctor.last_name) doctor_name,
                       rr.receipt_number refund_receipt_number,
                       original_receipt.receipt_number original_receipt_number,
                       concat_ws(' ', p.first_name, p.middle_name, p.last_name) patient_name,
                       p.uhid patient_uhid, a.appointment_number,
                       a.scheduled_start_at appointment_date_time, rr.issued_at refund_date_time,
                       r.execution_method, r.executed_amount, r.execution_reference, r.execution_notes,
                       coalesce(pm.name, pm.code, 'Unknown') original_payment_method,
                       case when pay.reference_number like 'PAY-%' then null
                            else pay.reference_number end original_transaction_reference,
                       r.amount refund_amount, pay.currency_code, r.reason refund_reason, r.status refund_status,
                       coalesce(nullif(concat_ws(' ', nullif(trim(approver.first_name), ''),
                           nullif(trim(approver.last_name), '')), ''),
                           approver.email, r.approved_by::text) approved_by,
                       coalesce(nullif(concat_ws(' ', nullif(trim(processor.first_name), ''),
                           nullif(trim(processor.last_name), '')), ''),
                           processor.email, rr.processed_by::text) processed_by
                from patient_refund_receipts rr
                join patient_refunds r on r.id = rr.patient_refund_id
                join patient_payments pay on pay.id = r.patient_payment_id
                join patient_bills b on b.id = pay.patient_bill_id
                join organizations o on o.id = b.organization_id
                join branches br on br.id = b.branch_id and br.organization_id = b.organization_id
                join patients p on p.id = b.patient_id
                left join hospital_settings hs on hs.organization_id = b.organization_id
                join appointments a on a.id = b.appointment_id
                    and a.organization_id = b.organization_id
                    and a.branch_id = b.branch_id
                    and a.patient_id = b.patient_id
                left join departments d on d.id = a.department_id
                left join doctor_profiles dp on dp.id = a.doctor_id
                left join users doctor on doctor.id = dp.user_id
                left join payment_methods pm on pm.id = pay.payment_method_id
                left join users approver on approver.id = r.approved_by
                left join users processor on processor.id = rr.processed_by
                left join lateral (
                    select pr.receipt_number
                    from patient_receipts pr
                    where pr.patient_payment_id = pay.id
                    order by pr.issued_at desc nulls last, pr.created_at desc, pr.id desc
                    limit 1
                ) original_receipt on true
                where rr.id = ? and rr.organization_id = ? and rr.branch_id = ?
                  and b.id = ? and b.appointment_id = ?
                """, (resultSet, rowNumber) -> new PatientRefundReceiptResponse(
                resultSet.getObject("refund_id", UUID.class),
                resultSet.getString("hospital_name"),
                resultSet.getString("hospital_legal_name"),
                resultSet.getString("hospital_registration_number"),
                resultSet.getString("hospital_phone"),
                resultSet.getString("hospital_email"),
                resultSet.getString("hospital_address"),
                resultSet.getString("branch_name"),
                resultSet.getString("branch_phone"),
                resultSet.getString("branch_address"),
                resultSet.getString("refund_receipt_number"),
                resultSet.getString("original_receipt_number"),
                resultSet.getString("patient_name"),
                resultSet.getString("patient_uhid"),
                resultSet.getString("appointment_number"),
                instant(resultSet, "appointment_date_time"),
                instant(resultSet, "refund_date_time"),
                resultSet.getString("original_payment_method"),
                resultSet.getString("original_transaction_reference"),
                resultSet.getBigDecimal("refund_amount"),
                resultSet.getString("currency_code"),
                resultSet.getString("refund_reason"),
                resultSet.getString("refund_status"),
                resultSet.getString("approved_by"),
                resultSet.getString("processed_by"),
                resultSet.getString("hospital_logo_url"),
                resultSet.getBigDecimal("consultation_fee"),
                resultSet.getString("department_name"),
                resultSet.getString("doctor_name"),
                resultSet.getString("branch_timezone"),
                resultSet.getString("execution_method"),
                resultSet.getBigDecimal("executed_amount"),
                resultSet.getString("execution_reference"),
                resultSet.getString("execution_notes")),
                receipt.getId(), bill.getOrganizationId(), bill.getBranchId(), bill.getId(), bill.getAppointmentId())
                .stream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "PATIENT_REFUND_RECEIPT_NOT_FOUND", "Refund receipt not found"));
    }

    private void validateRefundable(PatientPayment payment, PatientRefund refund) {
        requireSuccessfulPayment(payment);
        BigDecimal committed = repository.findByPatientPaymentId(payment.getId()).stream()
                .filter(r -> !r.getId().equals(refund.getId()) && COMMITTED_STATUSES.contains(r.getStatus()))
                .map(value -> value.getAmount()).reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        if (refund.getAmount() == null || refund.getAmount().signum() <= 0 || refund.getAmount().scale() > 4
                || payment.getAmount() == null
                || refund.getAmount().add(committed).compareTo(payment.getAmount()) > 0) {
            throw new ConflictException("PATIENT_REFUND_EXCEEDS_LIMIT",
                    "Refund amount exceeds the refundable amount for this payment");
        }
    }

    private static void validateExecution(PatientRefund refund, PatientRefundExecutionRequest execution) {
        if (execution == null) {
            throw new ConflictException("PATIENT_REFUND_EXECUTION_REQUIRED",
                    "Manual execution details are required to process a refund");
        }
        String method = execution.executionMethod() == null
                ? ""
                : execution.executionMethod().trim().toUpperCase(Locale.ROOT);
        if (!EXECUTION_METHODS.contains(method)) {
            throw new ConflictException("PATIENT_REFUND_EXECUTION_METHOD_INVALID",
                    "Execution method must be CASH, UPI, CARD, or BANK_TRANSFER");
        }
        if (execution.executedAmount() == null
                || execution.executedAmount().signum() <= 0
                || execution.executedAmount().scale() > 4
                || refund.getAmount() == null
                || execution.executedAmount().compareTo(refund.getAmount()) != 0) {
            throw new ConflictException("PATIENT_REFUND_EXECUTION_AMOUNT_MISMATCH",
                    "Executed amount must exactly match the approved refund amount");
        }
        if (execution.executedAt() == null || execution.executedAt().isAfter(Instant.now())) {
            throw new ConflictException("PATIENT_REFUND_EXECUTION_TIME_INVALID",
                    "Execution date and time must not be in the future");
        }
        if (execution.executionReference() != null && execution.executionReference().length() > 255) {
            throw new ConflictException("PATIENT_REFUND_EXECUTION_REFERENCE_INVALID",
                    "Execution reference must be at most 255 characters");
        }
        if (execution.executionNotes() != null && execution.executionNotes().length() > 500) {
            throw new ConflictException("PATIENT_REFUND_EXECUTION_NOTES_INVALID",
                    "Execution notes must be at most 500 characters");
        }
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static java.util.Map<String, Object> refundExecutionAuditSnapshot(
            String executionMethod, BigDecimal executedAmount, Instant executedAt, UUID processedBy) {
        java.util.Map<String, Object> snapshot = new java.util.LinkedHashMap<>();
        snapshot.put("status", STATUS_PROCESSED);
        snapshot.put("executionMethod", executionMethod);
        snapshot.put("executedAmount", executedAmount);
        snapshot.put("executedAt", executedAt);
        if (processedBy != null) {
            snapshot.put("processedBy", processedBy);
        }
        return snapshot;
    }

    private void requireSuccessfulPayment(PatientPayment payment) {
        if ((!"SUCCESS".equals(payment.getStatus()) && !"COMPLETED".equals(payment.getStatus()))
                || payment.getAmount() == null || payment.getAmount().signum() <= 0) {
            throw new ConflictException("PATIENT_REFUND_PAYMENT_UNPAID", "Only successful payments can be refunded");
        }
    }

    private PatientRefund requireForUpdate(UUID id) {
        return repository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(REFUND_NOT_FOUND_CODE, "Patient refund not found"));
    }

    private PatientPayment requirePaymentForUpdate(UUID id) {
        return paymentRepository.findForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "Patient payment not found"));
    }

    private PatientBill requireOrgMatch(PatientPayment payment) {
        PatientBill bill = billRepository.findById(payment.getPatientBillId())
                .orElseThrow(() -> new ResourceNotFoundException(BILL_NOT_FOUND_CODE, "Patient bill not found"));
        authorizationService.requireOrganizationMatch(bill.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(bill.getBranchId())) {
            throw new ResourceNotFoundException(REFUND_NOT_FOUND_CODE, "Patient refund not found");
        }
        return bill;
    }

    private void requireAnyRefundPermission(String action) {
        authorizationService.requireAnyPermission(
                refundPermission(action),
                nonConsultationPermission(action));
    }

    private void requireRefundPermission(PatientBill bill, String action) {
        authorizationService.requirePermission(
                bill.getAppointmentId() == null
                        ? nonConsultationPermission(action)
                        : refundPermission(action));
    }

    private static String refundPermission(String action) {
        if ("REQUEST".equals(action)) {
            return PERMISSION_REQUEST;
        }
        if ("APPROVE".equals(action)) {
            return PERMISSION_APPROVE;
        }
        return "PROCESS".equals(action) ? PERMISSION_PROCESS : "PATIENT_REFUND_" + action;
    }

    private static String nonConsultationPermission(String action) {
        return NON_CONSULTATION_PERMISSION_PREFIX + action;
    }

    private PatientPayment requirePayment(UUID id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "Patient payment not found"));
    }

    private PatientRefund require(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(REFUND_NOT_FOUND_CODE, "Patient refund not found"));
    }

    private static Instant instant(ResultSet resultSet, String column) throws SQLException {
        var timestamp = resultSet.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }
}

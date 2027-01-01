package com.hms.modules.appointment.service;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.appointment.dto.request.AppointmentRequest;
import com.hms.modules.appointment.dto.request.AppointmentMixedPaymentRequest;
import com.hms.modules.appointment.dto.response.AppointmentMixedPaymentResponse;
import com.hms.modules.appointment.dto.response.AppointmentPaymentHistoryResponse;
import com.hms.modules.appointment.dto.response.AppointmentPaymentRefundResponse;
import com.hms.modules.appointment.repository.AppointmentRepository;
import com.hms.modules.appointment.entity.Appointment;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.opd.service.NumberingService;
import com.hms.modules.patientbilling.dto.request.PatientPaymentRequest;
import com.hms.modules.patientbilling.dto.response.PatientPaymentResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientBillItem;
import com.hms.modules.patientbilling.entity.PaymentMethod;
import com.hms.modules.patientbilling.repository.PatientBillItemRepository;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientReceiptRepository;
import com.hms.modules.patientbilling.repository.PaymentMethodRepository;
import com.hms.modules.patientbilling.service.PatientPaymentService;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class AppointmentBillingService {
    private record ValidatedTender(UUID paymentMethodId, BigDecimal amount, String referenceNumber) {
    }

    private record PaymentHistoryEntry(
            UUID paymentId,
            UUID collectionId,
            String receiptNumber,
            Instant paidAt,
            BigDecimal amount,
            String paymentMethod,
            String transactionReference,
            String status,
            String collectedBy) {
    }

    private record RefundHistoryEntry(
            UUID paymentId,
            String status,
            BigDecimal amount,
            AppointmentPaymentRefundResponse response) {
    }

    public record Summary(
            String paymentStatus,
            BigDecimal paidAmount,
            BigDecimal outstandingAmount,
            String billNumber,
            String receiptNumber) {
    }

    private static final String PAY_NOW = "PAY_NOW";
    private static final String PAY_LATER = "PAY_LATER";
    private static final Set<String> CONSULTATION_PAYMENT_METHODS =
            Set.of("CASH", "UPI", "CARD", "BANK_TRANSFER");

    private final AppointmentRepository appointmentRepository;
    private final PatientBillRepository billRepository;
    private final PatientBillItemRepository billItemRepository;
    private final PaymentMethodRepository paymentMethodRepository;
    private final PatientReceiptRepository receiptRepository;
    private final PatientPaymentService paymentService;
    private final NumberingService numberingService;
    private final AuthorizationService authorizationService;
    private final AuditService auditService;
    private final JdbcTemplate jdbc;

    public AppointmentBillingService(
            AppointmentRepository appointmentRepository,
            PatientBillRepository billRepository,
            PatientBillItemRepository billItemRepository,
            PaymentMethodRepository paymentMethodRepository,
            PatientReceiptRepository receiptRepository,
            PatientPaymentService paymentService,
            NumberingService numberingService,
            AuthorizationService authorizationService,
            AuditService auditService,
            JdbcTemplate jdbc) {
        this.appointmentRepository = appointmentRepository;
        this.billRepository = billRepository;
        this.billItemRepository = billItemRepository;
        this.paymentMethodRepository = paymentMethodRepository;
        this.receiptRepository = receiptRepository;
        this.paymentService = paymentService;
        this.numberingService = numberingService;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
        this.jdbc = jdbc;
    }

    @Transactional
    public Summary createFor(Appointment appointment, AppointmentRequest request) {
        authorizationService.requirePermission("PATIENT_BILL_CREATE");
        BigDecimal fee = appointment.getConsultationFee();
        if (fee == null || fee.signum() < 0 || fee.scale() > 4) {
            throw new BusinessValidationException("APPOINTMENT_FEE_INVALID",
                    "A valid consultation fee snapshot is required before billing");
        }

        String choice = request.paymentChoice() == null
                ? PAY_LATER
                : request.paymentChoice().trim().toUpperCase(Locale.ROOT);
        if (!PAY_NOW.equals(choice) && !PAY_LATER.equals(choice)) {
            throw new BusinessValidationException("APPOINTMENT_PAYMENT_CHOICE_INVALID",
                    "Choose Pay Now or Pay Later");
        }

        BigDecimal amountReceived = request.amountReceived();
        if (PAY_NOW.equals(choice)) {
            authorizationService.requirePermission("PATIENT_PAYMENT_CREATE");
            if (request.paymentMethodId() == null) {
                throw new BusinessValidationException("APPOINTMENT_PAYMENT_METHOD_REQUIRED",
                        "Select a payment method for Pay Now");
            }
            if (amountReceived == null || amountReceived.signum() <= 0 || amountReceived.scale() > 4
                    || amountReceived.compareTo(fee) > 0) {
                throw new BusinessValidationException("APPOINTMENT_PAYMENT_AMOUNT_INVALID",
                        "Amount received must be greater than zero and no more than the consultation fee");
            }
            PaymentMethod method = paymentMethodRepository.findById(request.paymentMethodId())
                    .filter(item -> "ACTIVE".equalsIgnoreCase(item.getStatus())
                            && authorizationService.requireOrganizationId().equals(item.getOrganizationId()))
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "PAYMENT_METHOD_NOT_FOUND", "Active payment method not found"));
            String code = method.getCode() == null ? ""
                    : method.getCode().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
            if (!CONSULTATION_PAYMENT_METHODS.contains(code)) {
                throw new BusinessValidationException("APPOINTMENT_PAYMENT_METHOD_INVALID",
                        "Choose Cash, UPI, Card, or Bank Transfer");
            }
        } else if (request.paymentMethodId() != null || amountReceived != null) {
            throw new BusinessValidationException("APPOINTMENT_PAYMENT_FIELDS_NOT_ALLOWED",
                    "Payment method and amount are only accepted when Pay Now is selected");
        }

        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        Instant now = Instant.now();
        PatientBill bill = new PatientBill();
        bill.setOrganizationId(organizationId);
        bill.setBranchId(branchId);
        bill.setPatientId(appointment.getPatientId());
        bill.setAppointmentId(appointment.getId());
        bill.setBillNumber(numberingService.next("PATIENT_BILL", organizationId, branchId, "BL-"));
        bill.setStatus("ISSUED");
        bill.setGrossAmount(fee);
        bill.setDiscountAmount(BigDecimal.ZERO);
        bill.setTaxableAmount(fee);
        bill.setTaxAmount(BigDecimal.ZERO);
        bill.setRoundOff(BigDecimal.ZERO);
        bill.setGrandTotal(fee);
        bill.setPaidAmount(BigDecimal.ZERO);
        bill.setOutstandingAmount(fee);
        bill.setIssuedAt(now);
        bill.setCreatedAt(now);
        bill.setUpdatedAt(now);
        billRepository.saveAndFlush(bill);

        String doctorName = jdbc.queryForObject(
                "select concat_ws(' ', u.first_name, u.last_name) from doctor_profiles d "
                        + "join users u on u.id=d.user_id where d.id=?",
                String.class, appointment.getDoctorId());
        PatientBillItem item = new PatientBillItem();
        item.setPatientBillId(bill.getId());
        item.setServiceNameSnapshot(doctorName == null || doctorName.isBlank()
                ? "Consultation fee"
                : "Consultation fee - " + doctorName);
        item.setQuantity(BigDecimal.ONE);
        item.setUnitPrice(fee);
        item.setGrossAmount(fee);
        item.setDiscountAmount(BigDecimal.ZERO);
        item.setTaxableAmount(fee);
        item.setTaxAmount(BigDecimal.ZERO);
        item.setTotalAmount(fee);
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        billItemRepository.save(item);

        auditService.record(AuditService.AuditEntry.of(
                "BILLING", "PATIENT_BILL_CREATE", "PatientBill", bill.getId())
                .withPatient(bill.getPatientId()));
        auditService.record(AuditService.AuditEntry.of(
                "BILLING", "PATIENT_BILL_ISSUE", "PatientBill", bill.getId())
                .withPatient(bill.getPatientId()));

        if (PAY_LATER.equals(choice)) {
            return new Summary("UNPAID", BigDecimal.ZERO, fee, bill.getBillNumber(), null);
        }

        var payment = paymentService.create(bill.getId(), new PatientPaymentRequest(
                request.paymentMethodId(), amountReceived, appointment.getConsultationCurrency(), null));
        billRepository.flush();
        String receiptNumber = receiptRepository.findByPatientPaymentId(payment.id()).stream()
                .findFirst()
                .map(receipt -> receipt.getReceiptNumber())
                .orElseThrow(() -> new IllegalStateException(
                        "Payment was recorded without generating its receipt"));
        BigDecimal outstanding = fee.subtract(amountReceived).max(BigDecimal.ZERO);
        String status = outstanding.signum() == 0 ? "PAID" : "PARTIALLY_PAID";
        return new Summary(status, amountReceived, outstanding, bill.getBillNumber(), receiptNumber);
    }

    @Transactional
    public void cancelUnpaidAppointmentBill(Appointment appointment) {
        var billResult = billRepository.findByAppointmentIdForUpdate(appointment.getId());
        if (billResult.isEmpty()) return;

        PatientBill bill = billResult.get();
        if (!appointment.getId().equals(bill.getAppointmentId())
                || !appointment.getOrganizationId().equals(bill.getOrganizationId())
                || !appointment.getBranchId().equals(bill.getBranchId())
                || !appointment.getPatientId().equals(bill.getPatientId())) {
            throw new ResourceNotFoundException("APPOINTMENT_BILL_NOT_FOUND",
                    "Appointment billing record not found");
        }
        if (!"ISSUED".equalsIgnoreCase(bill.getStatus() == null ? "" : bill.getStatus().trim())
                || bill.getPaidAmount() == null
                || bill.getPaidAmount().signum() != 0) {
            return;
        }

        bill.setStatus("CANCELLED");
        bill.setOutstandingAmount(BigDecimal.ZERO);
        bill.setUpdatedAt(Instant.now());
        billRepository.saveAndFlush(bill);
        auditService.record(AuditService.AuditEntry
                .of("BILLING", "APPOINTMENT_BILL_CANCELLED", "PatientBill", bill.getId())
                .withPatient(bill.getPatientId())
                .withOrganization(bill.getOrganizationId())
                .withBranch(bill.getBranchId())
                .withSnapshot("ISSUED", "CANCELLED"));
    }

    @Transactional
    public com.hms.modules.patientbilling.dto.response.PatientPaymentResponse collectPayment(
            UUID appointmentId, PatientPaymentRequest request) {
        authorizationService.requirePermission("PATIENT_PAYMENT_CREATE");
        Appointment appointment = requireAppointment(appointmentId);
        PatientBill bill = requireAppointmentBill(appointment, true);
        if (!"ISSUED".equalsIgnoreCase(bill.getStatus())) {
            throw new ConflictException("PATIENT_PAYMENT_BILL_NOT_ISSUED",
                    "Payment is only allowed on issued bills");
        }
        if (request == null || request.paymentMethodId() == null) {
            throw new BusinessValidationException("APPOINTMENT_PAYMENT_METHOD_REQUIRED",
                    "Select a payment method");
        }
        if (request.amount() == null || request.amount().signum() <= 0 || request.amount().scale() > 4) {
            throw new BusinessValidationException("APPOINTMENT_PAYMENT_AMOUNT_INVALID",
                    "Payment amount must be greater than zero and have no more than four decimal places");
        }
        BigDecimal outstanding = bill.getOutstandingAmount() == null
                ? BigDecimal.ZERO : bill.getOutstandingAmount();
        if (request.amount().compareTo(outstanding) > 0) {
            throw new ConflictException("PATIENT_PAYMENT_EXCEEDS_OUTSTANDING",
                    "Payment amount cannot exceed the outstanding amount");
        }
        String currency = appointment.getConsultationCurrency();
        if (currency == null || currency.isBlank()
                || (request.currencyCode() != null && !currency.equalsIgnoreCase(request.currencyCode()))) {
            throw new BusinessValidationException("APPOINTMENT_PAYMENT_CURRENCY_INVALID",
                    "Payment currency must match the appointment consultation fee snapshot");
        }

        PaymentMethod method = paymentMethodRepository
                .findByIdAndOrganizationId(request.paymentMethodId(), appointment.getOrganizationId())
                .filter(item -> "ACTIVE".equalsIgnoreCase(item.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "PAYMENT_METHOD_NOT_FOUND", "Active payment method not found"));
        String code = method.getCode() == null ? ""
                : method.getCode().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
        if (!CONSULTATION_PAYMENT_METHODS.contains(code)) {
            throw new BusinessValidationException("APPOINTMENT_PAYMENT_METHOD_INVALID",
                    "Choose Cash, UPI, Card, or Bank Transfer");
        }

        return paymentService.create(bill.getId(), new PatientPaymentRequest(
                method.getId(), request.amount(), currency, request.referenceNumber()));
    }

    @Transactional
    public AppointmentMixedPaymentResponse collectMixedPayment(
            UUID appointmentId, AppointmentMixedPaymentRequest request) {
        authorizationService.requirePermission("PATIENT_PAYMENT_CREATE");
        Appointment appointment = requireAppointment(appointmentId);
        PatientBill bill = requireAppointmentBill(appointment, true);
        if (!"ISSUED".equalsIgnoreCase(bill.getStatus())) {
            throw new ConflictException("PATIENT_PAYMENT_BILL_NOT_ISSUED",
                    "Payment is only allowed on issued bills");
        }
        if (request == null || request.entries() == null || request.entries().isEmpty()) {
            throw new BusinessValidationException("APPOINTMENT_MIXED_PAYMENT_ENTRIES_REQUIRED",
                    "At least one payment entry is required");
        }
        String currency = appointment.getConsultationCurrency();
        if (currency == null || currency.isBlank()
                || (request.currencyCode() != null && !currency.equalsIgnoreCase(request.currencyCode()))) {
            throw new BusinessValidationException("APPOINTMENT_PAYMENT_CURRENCY_INVALID",
                    "Payment currency must match the appointment consultation fee snapshot");
        }

        List<ValidatedTender> tenders = new ArrayList<>(request.entries().size());
        BigDecimal collectedAmount = BigDecimal.ZERO;
        for (AppointmentMixedPaymentRequest.Entry entry : request.entries()) {
            if (entry == null || entry.paymentMethodId() == null) {
                throw new BusinessValidationException("APPOINTMENT_PAYMENT_METHOD_REQUIRED",
                        "Select a payment method for every entry");
            }
            if (entry.amount() == null || entry.amount().signum() <= 0 || entry.amount().scale() > 4) {
                throw new BusinessValidationException("APPOINTMENT_PAYMENT_AMOUNT_INVALID",
                        "Every payment amount must be greater than zero and have no more than four decimal places");
            }
            if (entry.referenceNumber() != null && entry.referenceNumber().length() > 255) {
                throw new BusinessValidationException("APPOINTMENT_PAYMENT_REFERENCE_INVALID",
                        "Transaction reference must be at most 255 characters");
            }

            PaymentMethod method = paymentMethodRepository
                    .findByIdAndOrganizationId(entry.paymentMethodId(), appointment.getOrganizationId())
                    .filter(item -> "ACTIVE".equalsIgnoreCase(item.getStatus()))
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "PAYMENT_METHOD_NOT_FOUND", "Active payment method not found"));
            String code = method.getCode() == null ? ""
                    : method.getCode().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
            if (!CONSULTATION_PAYMENT_METHODS.contains(code)) {
                throw new BusinessValidationException("APPOINTMENT_PAYMENT_METHOD_INVALID",
                        "Choose Cash, UPI, Card, or Bank Transfer for every entry");
            }

            String referenceNumber = entry.referenceNumber();
            if ("CASH".equals(code)) {
                if (referenceNumber != null && !referenceNumber.isBlank()) {
                    throw new BusinessValidationException("APPOINTMENT_CASH_REFERENCE_NOT_ALLOWED",
                            "Cash entries cannot include a transaction reference");
                }
                referenceNumber = null;
            } else if (referenceNumber != null) {
                referenceNumber = referenceNumber.trim();
                if (referenceNumber.isEmpty()) {
                    referenceNumber = null;
                }
            }

            tenders.add(new ValidatedTender(method.getId(), entry.amount(), referenceNumber));
            collectedAmount = collectedAmount.add(entry.amount());
        }

        BigDecimal outstanding = bill.getOutstandingAmount() == null
                ? BigDecimal.ZERO : bill.getOutstandingAmount();
        if (collectedAmount.compareTo(outstanding) > 0) {
            throw new ConflictException("PATIENT_PAYMENT_EXCEEDS_OUTSTANDING",
                    "Combined payment amount cannot exceed the outstanding amount");
        }

        UUID collectionId = UUID.randomUUID();
        List<PatientPaymentResponse> payments = new ArrayList<>(tenders.size());
        for (ValidatedTender tender : tenders) {
            payments.add(paymentService.create(bill.getId(), new PatientPaymentRequest(
                    tender.paymentMethodId(), tender.amount(), currency, tender.referenceNumber()), collectionId));
        }
        return new AppointmentMixedPaymentResponse(collectionId, collectedAmount, List.copyOf(payments));
    }

    @Transactional(readOnly = true)
    public List<AppointmentPaymentHistoryResponse> paymentHistory(UUID appointmentId) {
        authorizationService.requirePermission("PATIENT_PAYMENT_VIEW");
        Appointment appointment = requireAppointment(appointmentId);
        PatientBill bill = requireAppointmentBill(appointment, false);

        List<PaymentHistoryEntry> payments = jdbc.query("""
                select p.id payment_id, p.mixed_collection_id collection_id,
                       receipt.receipt_number, p.paid_at, p.amount,
                       coalesce(pm.name, pm.code, 'Unknown') payment_method,
                       case when p.reference_number like 'PAY-%' then null
                            else p.reference_number end transaction_reference,
                       p.status,
                       coalesce(nullif(concat_ws(' ', nullif(trim(collector.first_name), ''),
                           nullif(trim(collector.last_name), '')), ''),
                           collector.email, audit_actor.user_id::text, 'Unknown') collected_by
                from patient_payments p
                join patient_bills b on b.id = p.patient_bill_id
                left join payment_methods pm on pm.id = p.payment_method_id
                left join lateral (
                    select r.receipt_number
                    from patient_receipts r
                    where r.patient_payment_id = p.id
                    order by r.issued_at desc nulls last, r.created_at desc, r.id desc
                    limit 1
                ) receipt on true
                left join lateral (
                    select al.user_id
                    from audit_logs al
                    where al.entity_type = 'PatientPayment'
                      and al.entity_id = p.id
                      and al.action = 'PATIENT_PAYMENT_CREATE'
                    order by al.created_at desc, al.id desc
                    limit 1
                ) audit_actor on true
                left join users collector on collector.id = audit_actor.user_id
                where b.id = ?
                  and b.appointment_id = ?
                  and b.organization_id = ?
                  and b.branch_id = ?
                  and p.status in ('SUCCESS', 'COMPLETED')
                order by p.paid_at desc nulls last, p.created_at desc, p.id desc
                """, (resultSet, rowNumber) -> {
            Timestamp paidAt = resultSet.getTimestamp("paid_at");
            return new PaymentHistoryEntry(
                    resultSet.getObject("payment_id", UUID.class),
                    resultSet.getObject("collection_id", UUID.class),
                    resultSet.getString("receipt_number"),
                    paidAt == null ? null : paidAt.toInstant(),
                    resultSet.getBigDecimal("amount"),
                    resultSet.getString("payment_method"),
                    resultSet.getString("transaction_reference"),
                    resultSet.getString("status"),
                    resultSet.getString("collected_by"));
        }, bill.getId(), appointment.getId(), appointment.getOrganizationId(), appointment.getBranchId());

        if (payments.isEmpty()) {
            return List.of();
        }

        boolean canViewRefunds = authorizationService.hasPermission("PATIENT_REFUND_VIEW");
        boolean canRequestRefunds = authorizationService.hasPermission("PATIENT_REFUND_REQUEST");
        Map<UUID, BigDecimal> committedRefunds = new HashMap<>();
        Map<UUID, List<AppointmentPaymentRefundResponse>> refundsByPayment = new HashMap<>();

        if (canViewRefunds) {
            List<RefundHistoryEntry> refunds = jdbc.query("""
                    select r.patient_payment_id, r.id refund_id, rr.receipt_number,
                           r.created_at requested_at, r.processed_at, r.amount,
                           coalesce(rm.name, rm.code, 'Unknown') refund_method,
                           r.status, r.reason,
                           coalesce(nullif(concat_ws(' ', nullif(trim(requester.first_name), ''),
                               nullif(trim(requester.last_name), '')), ''),
                               requester.email, r.requested_by::text) requested_by,
                           coalesce(nullif(concat_ws(' ', nullif(trim(approver.first_name), ''),
                               nullif(trim(approver.last_name), '')), ''),
                               approver.email, r.approved_by::text) approved_by,
                           coalesce(nullif(concat_ws(' ', nullif(trim(processor.first_name), ''),
                               nullif(trim(processor.last_name), '')), ''),
                               processor.email, rr.processed_by::text) processed_by
                    from patient_refunds r
                    join patient_payments p on p.id = r.patient_payment_id
                    join patient_bills b on b.id = p.patient_bill_id
                    left join refund_methods rm on rm.id = r.refund_method_id
                    left join patient_refund_receipts rr on rr.patient_refund_id = r.id
                        and rr.organization_id = b.organization_id and rr.branch_id = b.branch_id
                    left join users requester on requester.id = r.requested_by
                    left join users approver on approver.id = r.approved_by
                    left join users processor on processor.id = rr.processed_by
                    where b.id = ? and b.appointment_id = ?
                      and b.organization_id = ? and b.branch_id = ?
                      and p.status in ('SUCCESS', 'COMPLETED')
                    order by r.created_at desc nulls last, r.id desc
                    """, (resultSet, rowNumber) -> {
                BigDecimal amount = resultSet.getBigDecimal("amount");
                String status = resultSet.getString("status");
                UUID paymentId = resultSet.getObject("patient_payment_id", UUID.class);
                AppointmentPaymentRefundResponse response = new AppointmentPaymentRefundResponse(
                        resultSet.getObject("refund_id", UUID.class),
                        resultSet.getString("receipt_number"),
                        toInstant(resultSet.getTimestamp("requested_at")),
                        toInstant(resultSet.getTimestamp("processed_at")),
                        amount,
                        resultSet.getString("refund_method"),
                        status,
                        resultSet.getString("reason"),
                        resultSet.getString("requested_by"),
                        resultSet.getString("approved_by"),
                        resultSet.getString("processed_by"));
                return new RefundHistoryEntry(paymentId, status, amount, response);
            }, bill.getId(), appointment.getId(), appointment.getOrganizationId(), appointment.getBranchId());

            for (RefundHistoryEntry refund : refunds) {
                if ("APPROVED".equals(refund.status()) || "PROCESSED".equals(refund.status())) {
                    committedRefunds.merge(refund.paymentId(),
                            refund.amount() == null ? BigDecimal.ZERO : refund.amount(),
                            (current, added) -> current.add(added));
                }
                refundsByPayment.computeIfAbsent(refund.paymentId(), ignored -> new ArrayList<>())
                        .add(refund.response());
            }
        } else if (canRequestRefunds) {
            jdbc.query("""
                    select r.patient_payment_id, coalesce(sum(r.amount), 0) committed_amount
                    from patient_refunds r
                    join patient_payments p on p.id = r.patient_payment_id
                    join patient_bills b on b.id = p.patient_bill_id
                    where b.id = ? and b.appointment_id = ?
                      and b.organization_id = ? and b.branch_id = ?
                      and p.status in ('SUCCESS', 'COMPLETED')
                      and r.status in ('APPROVED', 'PROCESSED')
                    group by r.patient_payment_id
                    """, resultSet -> {
                while (resultSet.next()) {
                    committedRefunds.put(
                            resultSet.getObject("patient_payment_id", UUID.class),
                            resultSet.getBigDecimal("committed_amount"));
                }
                return null;
            }, bill.getId(), appointment.getId(), appointment.getOrganizationId(), appointment.getBranchId());
        }

        boolean canSeeRefundableAmount = canViewRefunds || canRequestRefunds;
        return payments.stream().map(payment -> {
            BigDecimal remainingRefundableAmount = null;
            if (canSeeRefundableAmount) {
                BigDecimal amount = payment.amount() == null ? BigDecimal.ZERO : payment.amount();
                remainingRefundableAmount = amount.subtract(
                        committedRefunds.getOrDefault(payment.paymentId(), BigDecimal.ZERO)).max(BigDecimal.ZERO);
            }
            return new AppointmentPaymentHistoryResponse(
                    payment.paymentId(),
                    payment.collectionId(),
                    payment.receiptNumber(),
                    payment.paidAt(),
                    payment.amount(),
                    payment.paymentMethod(),
                    payment.transactionReference(),
                    payment.status(),
                    payment.collectedBy(),
                    remainingRefundableAmount,
                    canViewRefunds
                            ? List.copyOf(refundsByPayment.getOrDefault(payment.paymentId(), List.of()))
                            : List.of());
        }).toList();
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private Appointment requireAppointment(UUID appointmentId) {
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "APPOINTMENT_NOT_FOUND", "Appointment not found"));
        if (!organizationId.equals(appointment.getOrganizationId())
                || !branchId.equals(appointment.getBranchId())) {
            throw new ResourceNotFoundException("APPOINTMENT_NOT_FOUND", "Appointment not found");
        }
        return appointment;
    }

    private PatientBill requireAppointmentBill(Appointment appointment, boolean forUpdate) {
        var billResult = forUpdate
                ? billRepository.findByAppointmentIdForUpdate(appointment.getId())
                : billRepository.findByAppointmentId(appointment.getId());
        PatientBill bill = billResult
                .orElseThrow(() -> new ResourceNotFoundException(
                        "APPOINTMENT_BILL_NOT_FOUND", "Appointment billing record not found"));
        if (!appointment.getId().equals(bill.getAppointmentId())
                || !appointment.getOrganizationId().equals(bill.getOrganizationId())
                || !appointment.getBranchId().equals(bill.getBranchId())
                || !appointment.getPatientId().equals(bill.getPatientId())) {
            throw new ResourceNotFoundException("APPOINTMENT_BILL_NOT_FOUND",
                    "Appointment billing record not found");
        }
        return bill;
    }
}

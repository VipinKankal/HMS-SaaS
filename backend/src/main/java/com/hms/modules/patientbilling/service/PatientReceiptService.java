package com.hms.modules.patientbilling.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import java.util.List;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.patientbilling.dto.response.PatientReceiptResponse;
import com.hms.modules.patientbilling.dto.response.PatientReceiptTenderResponse;
import com.hms.modules.patientbilling.dto.response.PatientPaymentCollectionReceiptResponse;
import com.hms.modules.patientbilling.entity.PatientBill;
import com.hms.modules.patientbilling.entity.PatientPayment;
import com.hms.modules.patientbilling.entity.PatientPaymentCollection;
import com.hms.modules.patientbilling.entity.PatientReceipt;
import com.hms.modules.patientbilling.mapper.PatientReceiptMapper;
import com.hms.modules.patientbilling.repository.PatientBillRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentCollectionRepository;
import com.hms.modules.patientbilling.repository.PatientPaymentRepository;
import com.hms.modules.patientbilling.repository.PatientReceiptRepository;

@Service
public class PatientReceiptService {

    private static final String BILL_NOT_FOUND_CODE = "PATIENT_BILL_NOT_FOUND";
    private static final String PAYMENT_NOT_FOUND_CODE = "PATIENT_PAYMENT_NOT_FOUND";
    private static final String RECEIPT_NOT_FOUND_CODE = "PATIENT_RECEIPT_NOT_FOUND";
    private static final String PERMISSION_VIEW = "PATIENT_PAYMENT_VIEW";

    private final PatientReceiptRepository repository;
    private final PatientPaymentRepository paymentRepository;
    private final PatientPaymentCollectionRepository collectionRepository;
    private final PatientBillRepository billRepository;
    private final AuthorizationService authorizationService;
    private final JdbcTemplate jdbc;

    public PatientReceiptService(PatientReceiptRepository repository,
            PatientPaymentRepository paymentRepository,
            PatientPaymentCollectionRepository collectionRepository,
            PatientBillRepository billRepository,
            AuthorizationService authorizationService,
            JdbcTemplate jdbc) {
        this.repository = repository;
        this.paymentRepository = paymentRepository;
        this.collectionRepository = collectionRepository;
        this.billRepository = billRepository;
        this.authorizationService = authorizationService;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public PageResponse<PatientReceiptResponse> list(UUID patientId, int page, int size) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.requireBranchId();
        Pageable pageRequest = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "issuedAt"));
        Page<PatientReceipt> results = repository.search(patientId, organizationId, branchId, pageRequest);
        return PageResponse.from(results, PatientReceiptMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PatientReceiptResponse get(UUID id) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        PatientReceipt receipt = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(RECEIPT_NOT_FOUND_CODE, "Patient receipt not found"));
        PatientPayment payment = paymentRepository.findById(receipt.getPatientPaymentId())
                .orElseThrow(() -> new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "Patient payment not found"));
        PatientBill bill = billRepository.findById(payment.getPatientBillId())
                .orElseThrow(() -> new ResourceNotFoundException(BILL_NOT_FOUND_CODE, "Patient bill not found"));
        requireBillAccess(bill);
        return receiptDetails(receipt, false);
    }

    @Transactional(readOnly = true)
    public PatientReceiptResponse getByPayment(UUID paymentId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        PatientPayment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException(PAYMENT_NOT_FOUND_CODE, "Patient payment not found"));
        PatientBill bill = billRepository.findById(payment.getPatientBillId())
                .orElseThrow(() -> new ResourceNotFoundException(BILL_NOT_FOUND_CODE, "Patient bill not found"));
        requireBillAccess(bill);
        PatientReceipt receipt = repository.findByPatientPaymentId(paymentId).stream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(RECEIPT_NOT_FOUND_CODE, "Patient receipt not found"));
        return receiptDetails(receipt, false);
    }

    @Transactional(readOnly = true)
    public PatientPaymentCollectionReceiptResponse getCollectionReceipt(UUID collectionId) {
        authorizationService.requirePermission(PERMISSION_VIEW);
        PatientPaymentCollection collection = collectionRepository.findById(collectionId)
                .filter(item -> "MIXED".equals(item.getCollectionType()))
                .orElseThrow(() -> new ResourceNotFoundException(
                        RECEIPT_NOT_FOUND_CODE, "Mixed payment collection receipt not found"));
        authorizationService.requireOrganizationMatch(collection.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(collection.getBranchId())) {
            throw new ResourceNotFoundException(
                    RECEIPT_NOT_FOUND_CODE, "Mixed payment collection receipt not found");
        }

        PatientPayment payment = paymentRepository
                .findFirstByPatientPaymentCollectionIdAndStatusInOrderByPaidAtAscCreatedAtAsc(
                        collectionId, List.of("SUCCESS", "COMPLETED"))
                .orElseThrow(() -> new ResourceNotFoundException(
                        RECEIPT_NOT_FOUND_CODE, "Mixed payment collection receipt not found"));
        PatientReceipt receipt = repository.findByPatientPaymentId(payment.getId()).stream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        RECEIPT_NOT_FOUND_CODE, "Mixed payment collection receipt not found"));
        PatientReceiptResponse details = receiptDetails(receipt, true);
        return new PatientPaymentCollectionReceiptResponse(
                collection.getId(),
                details.hospitalName(),
                details.hospitalLogoUrl(),
                details.hospitalLegalName(),
                details.hospitalRegistrationNumber(),
                details.hospitalPhone(),
                details.hospitalEmail(),
                details.hospitalAddress(),
                details.branchName(),
                details.branchPhone(),
                details.branchAddress(),
                details.patientId(),
                details.patientName(),
                details.patientUhid(),
                details.appointmentId(),
                details.appointmentNumber(),
                details.appointmentDateTime(),
                details.departmentName(),
                details.doctorName(),
                details.consultationFee(),
                collection.getCurrencyCode(),
                collection.getTotalAmount(),
                collection.getCollectedAt(),
                details.remainingBalance(),
                details.collectedBy(),
                details.tenders(),
                details.timeZone());
    }

    private PatientReceiptResponse receiptDetails(PatientReceipt receipt, boolean consolidatedCollection) {
        List<ReceiptDetailsRow> queryRows = jdbc.query("""
                select r.id, r.patient_payment_id, r.receipt_number, r.document_id, r.issued_at, r.created_at,
                       coalesce(nullif(trim(hs.hospital_name), ''), o.name) hospital_name,
                       hs.logo_url hospital_logo_url, coalesce(hs.legal_name, o.legal_name) hospital_legal_name,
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
                               nullif(trim(o.postal_code), ''), '')) hospital_address,
                       br.name branch_name, br.phone branch_phone, br.timezone branch_timezone,
                       nullif(concat_ws(', ', nullif(trim(br.address_line1), ''),
                           nullif(trim(br.address_line2), ''), nullif(trim(br.city), ''),
                           nullif(trim(br.state), ''), nullif(trim(br.country), ''),
                           nullif(trim(br.postal_code), '')), '') branch_address,
                       p.id patient_id, concat_ws(' ', p.first_name, p.middle_name, p.last_name) patient_name,
                       p.uhid patient_uhid,
                       a.id appointment_id, a.appointment_number,
                       a.scheduled_start_at appointment_date_time, d.name department_name,
                       concat_ws(' ', du.first_name, du.last_name) doctor_name,
                       a.consultation_fee_snapshot consultation_fee, pay.currency_code,
                       pay.amount amount_received, coalesce(pm.name, pm.code, 'Unknown') payment_method,
                       case when pay.reference_number like 'PAY-%' then null
                            else pay.reference_number end transaction_reference,
                       coalesce(nullif(trim(collection.collected_by_name), ''),
                           nullif(concat_ws(' ', nullif(trim(collector.first_name), ''),
                           nullif(trim(collector.last_name), '')), ''), collector.email,
                           audit_actor.user_id::text, 'Unknown') collected_by,
                       coalesce(collection.collected_by, audit_actor.user_id) collected_by_employee_id,
                       collection.collected_by_role,
                       r.remaining_balance_snapshot remaining_balance,
                       pay.patient_payment_collection_id collection_id, b.id bill_id
                from patient_receipts r
                join patient_payments pay on pay.id = r.patient_payment_id
                join patient_bills b on b.id = pay.patient_bill_id
                join organizations o on o.id = b.organization_id
                join branches br on br.id = b.branch_id and br.organization_id = b.organization_id
                left join hospital_settings hs on hs.organization_id = b.organization_id
                join patients p on p.id = b.patient_id
                left join appointments a on a.id = b.appointment_id
                    and a.organization_id = b.organization_id and a.branch_id = b.branch_id
                    and a.patient_id = b.patient_id
                left join departments d on d.id = a.department_id
                left join doctor_profiles dp on dp.id = a.doctor_id
                left join users du on du.id = dp.user_id
                left join payment_methods pm on pm.id = pay.payment_method_id
                left join lateral (
                    select al.user_id from audit_logs al
                    where al.entity_type = 'PatientPayment' and al.entity_id = pay.id
                      and al.action = 'PATIENT_PAYMENT_CREATE'
                    order by al.created_at desc, al.id desc limit 1
                ) audit_actor on true
                left join patient_payment_collections collection
                    on collection.id = pay.patient_payment_collection_id
                left join users collector on collector.id = audit_actor.user_id
                where r.id = ? and b.organization_id = ? and b.branch_id = ?
                """, (resultSet, rowNumber) -> new ReceiptDetailsRow(
                new PatientReceiptResponse(
                        resultSet.getObject("id", UUID.class),
                        resultSet.getObject("patient_payment_id", UUID.class),
                        resultSet.getString("receipt_number"),
                        resultSet.getObject("document_id", UUID.class),
                        instant(resultSet, "issued_at"),
                        instant(resultSet, "created_at"),
                        resultSet.getString("hospital_name"),
                        resultSet.getString("hospital_logo_url"),
                        resultSet.getString("hospital_legal_name"),
                        resultSet.getString("hospital_registration_number"),
                        resultSet.getString("hospital_phone"),
                        resultSet.getString("hospital_email"),
                        resultSet.getString("hospital_address"),
                        resultSet.getString("branch_name"),
                        resultSet.getString("branch_phone"),
                        resultSet.getString("branch_address"),
                        resultSet.getObject("patient_id", UUID.class),
                        resultSet.getString("patient_name"),
                        resultSet.getString("patient_uhid"),
                        resultSet.getObject("appointment_id", UUID.class),
                        resultSet.getString("appointment_number"),
                        instant(resultSet, "appointment_date_time"),
                        resultSet.getString("department_name"),
                        resultSet.getString("doctor_name"),
                        resultSet.getBigDecimal("consultation_fee"),
                        resultSet.getString("currency_code"),
                        resultSet.getBigDecimal("amount_received"),
                        resultSet.getString("payment_method"),
                        resultSet.getString("transaction_reference"),
                        resultSet.getString("collected_by"),
                        resultSet.getBigDecimal("remaining_balance"),
                        resultSet.getObject("collection_id", UUID.class),
                        null,
                        List.of(),
                        resultSet.getString("branch_timezone"),
                        resultSet.getObject("collected_by_employee_id", UUID.class),
                        resultSet.getString("collected_by_role")),
                resultSet.getObject("bill_id", UUID.class)), receipt.getId(),
                authorizationService.requireOrganizationId(), authorizationService.requireBranchId());

        ReceiptDetailsRow details = queryRows.stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(RECEIPT_NOT_FOUND_CODE, "Patient receipt not found"));
        List<PatientReceiptTenderResponse> tenders = loadTenders(
                details.response().collectionId(), details.response().patientPaymentId(),
                details.billId(), consolidatedCollection);
        BigDecimal collectionTotal = BigDecimal.ZERO;
        for (PatientReceiptTenderResponse tender : tenders) {
            BigDecimal amount = tender.amount();
            if (amount != null) {
                collectionTotal = collectionTotal.add(amount);
            }
        }
        BigDecimal remainingBalance = tenders.isEmpty()
                ? details.response().remainingBalance()
                : tenders.getLast().remainingBalance();
        PatientReceiptResponse response = details.response();
        return new PatientReceiptResponse(
                response.id(), response.patientPaymentId(), response.receiptNumber(), response.documentId(),
                response.issuedAt(), response.createdAt(), response.hospitalName(), response.hospitalLogoUrl(),
                response.hospitalLegalName(), response.hospitalRegistrationNumber(), response.hospitalPhone(),
                response.hospitalEmail(), response.hospitalAddress(), response.branchName(), response.branchPhone(),
                response.branchAddress(), response.patientId(), response.patientName(), response.patientUhid(),
                response.appointmentId(), response.appointmentNumber(), response.appointmentDateTime(),
                response.departmentName(), response.doctorName(), response.consultationFee(),
                response.currencyCode(), response.amountReceived(), response.paymentMethod(),
                response.transactionReference(), response.collectedBy(), remainingBalance,
                response.collectionId(), collectionTotal, tenders, response.timeZone(),
                response.collectedByEmployeeId(), response.collectedByRole());
    }

    private List<PatientReceiptTenderResponse> loadTenders(
            UUID collectionId, UUID paymentId, UUID billId, boolean consolidatedCollection) {
        String scope = consolidatedCollection
                ? "p.patient_payment_collection_id = ? and p.patient_bill_id = ?"
                : "p.id = ? and p.patient_bill_id = ?";
        Object[] args = consolidatedCollection
                ? new Object[] {collectionId, billId}
                : new Object[] {paymentId, billId};
        return jdbc.query("""
                select p.id payment_id, r.receipt_number, p.paid_at, p.amount,
                       coalesce(pm.name, pm.code, 'Unknown') payment_method,
                       case when p.reference_number like 'PAY-%' then null
                            else p.reference_number end transaction_reference,
                       p.status, r.remaining_balance_snapshot
                from patient_payments p
                join patient_receipts r on r.patient_payment_id = p.id
                left join payment_methods pm on pm.id = p.payment_method_id
                where %s and p.status in ('SUCCESS', 'COMPLETED')
                order by p.paid_at asc nulls last, r.created_at asc, p.id asc
                """.replace("%s", scope), (resultSet, rowNumber) -> new PatientReceiptTenderResponse(
                resultSet.getObject("payment_id", UUID.class),
                resultSet.getString("receipt_number"),
                instant(resultSet, "paid_at"),
                resultSet.getBigDecimal("amount"),
                resultSet.getString("payment_method"),
                resultSet.getString("transaction_reference"),
                resultSet.getString("status"),
                resultSet.getBigDecimal("remaining_balance_snapshot")), args);
    }

    private void requireBillAccess(PatientBill bill) {
        authorizationService.requireOrganizationMatch(bill.getOrganizationId());
        if (!authorizationService.requireBranchId().equals(bill.getBranchId())) {
            throw new ResourceNotFoundException(RECEIPT_NOT_FOUND_CODE, "Patient receipt not found");
        }
    }

    private static Instant instant(ResultSet resultSet, String column) throws SQLException {
        Timestamp timestamp = resultSet.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }

    private record ReceiptDetailsRow(PatientReceiptResponse response, UUID billId) {
    }
}

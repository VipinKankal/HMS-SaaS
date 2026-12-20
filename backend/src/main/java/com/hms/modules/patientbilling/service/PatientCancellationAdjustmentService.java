package com.hms.modules.patientbilling.service;

import com.hms.common.exception.BusinessValidationException;
import com.hms.common.exception.ConflictException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipd.service.IpdFinancialService;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PatientCancellationAdjustmentService {

    private record BillCredit(
            UUID billId,
            UUID organizationId,
            UUID branchId,
            UUID patientId,
            UUID admissionId,
            BigDecimal amount) { }

    private final JdbcTemplate jdbc;
    private final AuthorizationService authorization;
    private final AuditService audit;
    private final IpdFinancialService ipdFinancial;

    public PatientCancellationAdjustmentService(
            JdbcTemplate jdbc,
            AuthorizationService authorization,
            AuditService audit,
            IpdFinancialService ipdFinancial) {
        this.jdbc = jdbc;
        this.authorization = authorization;
        this.audit = audit;
        this.ipdFinancial = ipdFinancial;
    }

    @Transactional
    public void creditCancelledClinicalCharges(
            String sourceType,
            UUID sourceId,
            UUID organizationId,
            UUID branchId,
            UUID patientId,
            List<UUID> chargeIds,
            String reason) {
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new BusinessValidationException(
                    "CANCELLATION_REASON_REQUIRED", "Cancellation reason is required (maximum 500 characters)");
        }
        List<UUID> ids = List.copyOf(new LinkedHashSet<>(chargeIds));
        if (ids.isEmpty()) {
            return;
        }

        String placeholders = ids.stream().map(ignored -> "?").collect(Collectors.joining(","));
        List<Object> scopeArguments = new ArrayList<>(List.of(organizationId, branchId, patientId));
        scopeArguments.addAll(ids);
        Integer chargeCount = jdbc.queryForObject("""
                select count(*) from patient_charges
                where organization_id=? and branch_id=? and patient_id=? and id in (%s)
                """.formatted(placeholders), Integer.class, scopeArguments.toArray());
        if (chargeCount == null || chargeCount != ids.size()) {
            throw new ConflictException(
                    "CANCELLATION_CHARGE_SCOPE_MISMATCH", "One or more order charges are outside this patient and branch");
        }

        List<BillCredit> credits = jdbc.query("""
                select b.id as bill_id,b.organization_id,b.branch_id,b.patient_id,c.admission_id,
                       sum(i.total_amount) as credit_amount
                from patient_bill_items i
                join patient_charges c on c.id=i.patient_charge_id
                join patient_bills b on b.id=i.patient_bill_id
                where c.organization_id=? and c.branch_id=? and c.patient_id=? and c.id in (%s)
                group by b.id,b.organization_id,b.branch_id,b.patient_id,c.admission_id
                order by b.id
                """.formatted(placeholders),
                (rs, row) -> new BillCredit(
                        rs.getObject("bill_id", UUID.class),
                        rs.getObject("organization_id", UUID.class),
                        rs.getObject("branch_id", UUID.class),
                        rs.getObject("patient_id", UUID.class),
                        rs.getObject("admission_id", UUID.class),
                        rs.getBigDecimal("credit_amount")),
                scopeArguments.toArray());

        Integer orphanedBilledCharges = jdbc.queryForObject("""
                select count(*) from patient_charges c
                where c.organization_id=? and c.branch_id=? and c.patient_id=? and c.id in (%s)
                  and c.status='BILLED'
                  and not exists(select 1 from patient_bill_items i where i.patient_charge_id=c.id)
                """.formatted(placeholders), Integer.class, scopeArguments.toArray());
        if (orphanedBilledCharges != null && orphanedBilledCharges > 0) {
            throw new ConflictException(
                    "CANCELLATION_BILL_LINK_MISSING", "A billed order charge has no invoice item; reconciliation is required");
        }

        for (BillCredit credit : credits) {
            if (credit.amount() == null || credit.amount().signum() < 0) {
                throw new ConflictException("CANCELLATION_AMOUNT_INVALID", "Invoice cancellation amount is invalid");
            }
            if (credit.amount().signum() == 0) {
                continue;
            }
            authorization.requireRole("HOSPITAL_OWNER");
            Map<String, Object> bill = jdbc.queryForMap(
                    "select id,organization_id,branch_id,patient_id,status,grand_total,outstanding_amount "
                            + "from patient_bills where id=? for update",
                    credit.billId());
            if (!credit.organizationId().equals(bill.get("organization_id"))
                    || !credit.branchId().equals(bill.get("branch_id"))
                    || !credit.patientId().equals(bill.get("patient_id"))
                    || !"ISSUED".equals(bill.get("status"))) {
                throw new ConflictException(
                        "CANCELLATION_INVOICE_INVALID", "Only the matching issued invoice can be adjusted");
            }

            if (credit.admissionId() != null) {
                UUID idempotencyKey = adjustmentId(sourceType, sourceId, credit.billId());
                ipdFinancial.entry(credit.admissionId(), new IpdFinancialService.Entry(
                        "CREDIT_NOTE",
                        credit.amount(),
                        credit.billId(),
                        reason,
                        sourceType + "_ORDER_CANCELLATION:" + sourceId,
                        idempotencyKey,
                        null));
                continue;
            }

            UUID adjustmentId = adjustmentId(sourceType, sourceId, credit.billId());
            List<Map<String, Object>> existing = jdbc.queryForList(
                    "select patient_bill_id,adjustment_type,amount,reason from patient_adjustments where id=?",
                    adjustmentId);
            if (!existing.isEmpty()) {
                Map<String, Object> adjustment = existing.getFirst();
                if (!credit.billId().equals(adjustment.get("patient_bill_id"))
                        || !"CREDIT_NOTE".equals(adjustment.get("adjustment_type"))
                        || credit.amount().compareTo((BigDecimal) adjustment.get("amount")) != 0
                        || !reason.equals(adjustment.get("reason"))) {
                    throw new ConflictException(
                            "CANCELLATION_ADJUSTMENT_CONFLICT", "Cancellation adjustment was previously recorded differently");
                }
                continue;
            }

            BigDecimal priorCredits = jdbc.queryForObject("""
                    select coalesce(sum(case when adjustment_type='CREDIT_NOTE' then amount
                                             when adjustment_type='DEBIT_NOTE' then -amount else 0 end),0)
                    from patient_adjustments where patient_bill_id=?
                    """, BigDecimal.class, credit.billId());
            BigDecimal grandTotal = (BigDecimal) bill.get("grand_total");
            if (credit.amount().compareTo(grandTotal.subtract(priorCredits)) > 0) {
                throw new ConflictException(
                        "CANCELLATION_CREDIT_EXCEEDS_BILL", "Cancellation credit exceeds the adjusted invoice total");
            }

            BigDecimal outstanding = (BigDecimal) bill.get("outstanding_amount");
            BigDecimal updatedOutstanding = outstanding.subtract(credit.amount()).max(BigDecimal.ZERO);
            jdbc.update("update patient_bills set outstanding_amount=?,updated_at=now() where id=?",
                    updatedOutstanding, credit.billId());
            UUID actor = authorization.currentUserId();
            jdbc.update("""
                    insert into patient_adjustments
                        (id,patient_bill_id,adjustment_type,amount,reason,approved_by,created_by,created_at,updated_at)
                    values(?,?,'CREDIT_NOTE',?,?,?,?,now(),now())
                    """, adjustmentId, credit.billId(), credit.amount(), reason, actor, actor);
            audit.record(AuditService.AuditEntry.of(
                            "BILLING", "CLINICAL_ORDER_CANCELLATION_CREDIT", "PatientBill", credit.billId())
                    .withPatient(credit.patientId())
                    .withOrganization(credit.organizationId())
                    .withBranch(credit.branchId())
                    .withSnapshot(null, Map.of(
                            "adjustmentId", adjustmentId,
                            "sourceType", sourceType,
                            "sourceId", sourceId,
                            "amount", credit.amount(),
                            "reason", reason,
                            "performedBy", actor)));
        }

        List<Object> cancellationArguments = new ArrayList<>(ids);
        cancellationArguments.add(organizationId);
        cancellationArguments.add(branchId);
        cancellationArguments.add(patientId);
        jdbc.update("""
                update patient_charges c set status='CANCELLED',updated_at=now()
                where c.id in (%s) and c.organization_id=? and c.branch_id=? and c.patient_id=?
                  and c.status='ACTIVE'
                  and not exists(select 1 from patient_bill_items i where i.patient_charge_id=c.id)
                """.formatted(placeholders), cancellationArguments.toArray());
    }

    private static UUID adjustmentId(String sourceType, UUID sourceId, UUID billId) {
        String value = "clinical-cancellation:" + sourceType + ":" + sourceId + ":" + billId;
        return UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8));
    }
}

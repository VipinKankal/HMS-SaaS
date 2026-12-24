package com.hms.modules.ipd.service;

import com.hms.common.exception.*;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipd.service.IpdAccommodationCalculator.*;
import com.hms.modules.ipd.dto.request.AdmissionRequest;
import com.hms.modules.ipd.dto.response.DischargeDepartmentBalance;
import com.hms.modules.ipd.dto.response.DischargeInvoiceBalance;
import com.hms.modules.patientbilling.dto.response.PatientFinancialSummaryResponse;
import com.hms.modules.patientbilling.dto.request.PatientBillCreateRequest;
import com.hms.modules.patientbilling.dto.request.PatientPaymentRequest;
import com.hms.modules.patientbilling.dto.response.PatientBillResponse;
import com.hms.modules.patientbilling.repository.PatientReceiptRepository;
import com.hms.modules.patientbilling.service.PatientBillService;
import com.hms.modules.patientbilling.service.PatientPaymentService;
import com.hms.security.AuthorizationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Bridges locked occupancy into the existing patient charge / bill / payment
 * ledger.
 */
@Service
public class IpdBillingService {
    private static final String HOURLY_OCCUPANCY_POLICY =
            "ADMISSION_ROLLING_24H_HOURLY_PRORATA_ASIA_KOLKATA_FINAL_ASSIGNMENT_GRACE_V2";
    private static final String LEGACY_OCCUPANCY_POLICY = "ADMISSION_ROLLING_24H_CONFIGURABLE_GRACE_V1";

    public record DischargeSettlement(
            BigDecimal totalIpdBill,
            BigDecimal totalPaid,
            BigDecimal outstandingAmount,
            String paymentStatus,
            String billingClearanceStatus,
            String settlementStatus,
            boolean settled,
            String reason,
            BigDecimal totalPatientBill,
            BigDecimal totalRefund,
            BigDecimal advanceReceived,
            BigDecimal unappliedAdvance,
            List<DischargeDepartmentBalance> departmentBalances,
            List<DischargeInvoiceBalance> outstandingInvoices) {
    }

    record PatientWideSettlement(
            BigDecimal billed,
            BigDecimal paid,
            BigDecimal outstanding,
            BigDecimal refunds,
            BigDecimal advanceReceived,
            BigDecimal unappliedAdvance,
            List<DischargeDepartmentBalance> departments,
            List<DischargeInvoiceBalance> dueInvoices,
            List<PatientFinancialSummaryResponse.Invoice> invoices) { }

    private final JdbcTemplate jdbc;
    private final AuthorizationService auth;
    private final AuditService audit;
    private final ObjectMapper json;
    private final com.hms.modules.ipdpackage.service.IpdPackageAccommodation packageAccommodation;
    private final IpdBillingIdentities identities;
    private final PatientBillService patientBills;
    private final PatientPaymentService patientPayments;
    private final PatientReceiptRepository patientReceipts;

    public IpdBillingService(JdbcTemplate jdbc, AuthorizationService auth, AuditService audit, ObjectMapper json,
            com.hms.modules.ipdpackage.service.IpdPackageAccommodation packageAccommodation,
            IpdBillingIdentities identities,
            PatientBillService patientBills, PatientPaymentService patientPayments,
            PatientReceiptRepository patientReceipts) {
        this.jdbc = jdbc;
        this.auth = auth;
        this.audit = audit;
        this.json = json;
        this.packageAccommodation = packageAccommodation;
        this.identities = identities;
        this.patientBills = patientBills;
        this.patientPayments = patientPayments;
        this.patientReceipts = patientReceipts;
    }

    public Map<String, Object> admission(UUID id, boolean lock) {
        var rows = jdbc.queryForList(
                "select * from admissions where id=? and organization_id=?" + (lock ? " for update" : ""), id,
                auth.requireOrganizationId());
        if (rows.isEmpty())
            throw new ResourceNotFoundException("ADMISSION_NOT_FOUND", "Admission is unavailable");
        var a = rows.getFirst();
        if (!auth.hasRole("HOSPITAL_OWNER") && !Objects.equals(a.get("branch_id"), auth.requireBranchId()))
            throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Admission belongs to another branch");
        return a;
    }

    private static BusinessValidationException invalid(String message) {
        return new BusinessValidationException("IPD_BILLING_REVIEW_REQUIRED", message);
    }

    @Transactional(readOnly = true)
    public Map<UUID, BigDecimal> bedStayRates(UUID id) {
        if (!auth.hasRole("HOSPITAL_OWNER"))
            auth.requireAnyPermission("PATIENT_BILL_VIEW", "PATIENT_PAYMENT_VIEW");
        admission(id, false);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select s.calculation,c.gross_amount
                from ipd_charge_sources s
                join patient_charges c on c.id=s.patient_charge_id
                where s.admission_id=? and s.source_key like 'ACCOMMODATION_CYCLE:%'
                  and c.status in ('ACTIVE','BILLED')
                order by split_part(s.source_key,':',2)::integer,
                         case when s.source_key like '%:SETTLEMENT' then 2
                              when s.source_key like '%:ACCRUAL:%' then 1 else 0 end,
                         case when s.source_key like '%:ACCRUAL:%'
                              then split_part(s.source_key,':',4)::integer else 0 end,
                         s.id
                """, id);
        Map<UUID, BigDecimal> ratesByAssignment = new HashMap<>();
        jdbc.queryForList("""
                select id, ipd_daily_tariff
                from bed_assignments
                where admission_id=? and ipd_daily_tariff is not null
                """, id).forEach(assignment -> ratesByAssignment.put(
                        (UUID) assignment.get("id"),
                        new BigDecimal(String.valueOf(assignment.get("ipd_daily_tariff")))));
        ratesByAssignment.putAll(calculatePostedBedStayRates(rows, json));
        return Map.copyOf(ratesByAssignment);
    }

    static Map<UUID, BigDecimal> calculatePostedBedStayRates(
            List<Map<String, Object>> rows, ObjectMapper json) {
        Map<Integer, Map<UUID, BigDecimal>> previousAmountsByCycle = new HashMap<>();
        Map<Integer, Map<UUID, BigDecimal>> previousSecondsByCycle = new HashMap<>();
        Map<UUID, BigDecimal> billedAmountsByAssignment = new HashMap<>();
        Map<UUID, BigDecimal> occupiedSecondsByAssignment = new HashMap<>();
        for (Map<String, Object> row : rows) {
            tools.jackson.databind.JsonNode calculation = json.readTree(String.valueOf(row.get("calculation")));
            tools.jackson.databind.JsonNode cycle = calculation == null
                    ? null
                    : calculation.path("cycle");
            if (cycle == null || !cycle.isObject()
                    || !cycle.path("number").isIntegralNumber()
                    || !cycle.path("number").canConvertToInt()
                    || !cycle.path("allocations").isArray()) {
                throw invalid("Posted accommodation charge has invalid bed allocation details; financial review is required");
            }

            Map<UUID, BigDecimal> currentAmounts = new HashMap<>();
            Map<UUID, BigDecimal> currentSeconds = new HashMap<>();
            for (tools.jackson.databind.JsonNode allocation : cycle.path("allocations")) {
                if (!allocation.isObject()
                        || !allocation.path("assignmentId").isString()
                        || !allocation.path("amount").isNumber()
                        || !allocation.path("seconds").isNumber()) {
                    throw invalid("Posted accommodation charge has invalid bed allocation details; financial review is required");
                }
                UUID assignmentId;
                try {
                    assignmentId = UUID.fromString(allocation.path("assignmentId").asString());
                } catch (IllegalArgumentException exception) {
                    throw invalid("Posted accommodation charge has an invalid bed assignment; financial review is required");
                }
                BigDecimal amount = allocation.path("amount").decimalValue();
                if (amount.signum() < 0) {
                    throw invalid("Posted accommodation charge has a negative bed allocation; financial review is required");
                }
                BigDecimal seconds = allocation.path("seconds").decimalValue();
                if (seconds.signum() < 0) {
                    throw invalid("Posted accommodation charge has a negative bed duration; financial review is required");
                }
                currentAmounts.put(assignmentId,
                    currentAmounts.getOrDefault(assignmentId, BigDecimal.ZERO).add(amount));
                currentSeconds.put(assignmentId,
                    currentSeconds.getOrDefault(assignmentId, BigDecimal.ZERO).add(seconds));
            }

            int cycleId = cycle.path("number").intValue();
            if (cycleId < 1) {
                throw invalid("Posted accommodation charge has an invalid cycle; financial review is required");
            }
            Map<UUID, BigDecimal> previousAmounts = previousAmountsByCycle.getOrDefault(cycleId, Map.of());
            Map<UUID, BigDecimal> previousSeconds = previousSecondsByCycle.getOrDefault(cycleId, Map.of());
            Set<UUID> assignmentIds = new HashSet<>(previousAmounts.keySet());
            assignmentIds.addAll(previousSeconds.keySet());
            assignmentIds.addAll(currentAmounts.keySet());
            assignmentIds.addAll(currentSeconds.keySet());
            BigDecimal allocationDeltaTotal = BigDecimal.ZERO;
            for (UUID assignmentId : assignmentIds) {
                BigDecimal amountDelta = currentAmounts.getOrDefault(assignmentId, BigDecimal.ZERO)
                        .subtract(previousAmounts.getOrDefault(assignmentId, BigDecimal.ZERO));
                BigDecimal secondsDelta = currentSeconds.getOrDefault(assignmentId, BigDecimal.ZERO)
                        .subtract(previousSeconds.getOrDefault(assignmentId, BigDecimal.ZERO));
                if (amountDelta.signum() < 0 || secondsDelta.signum() < 0) {
                    throw invalid("Posted bed allocation decreased between snapshots; financial review is required");
                }
                allocationDeltaTotal = allocationDeltaTotal.add(amountDelta);
                billedAmountsByAssignment.put(assignmentId,
                    billedAmountsByAssignment.getOrDefault(assignmentId, BigDecimal.ZERO).add(amountDelta));
                occupiedSecondsByAssignment.put(assignmentId,
                    occupiedSecondsByAssignment.getOrDefault(assignmentId, BigDecimal.ZERO).add(secondsDelta));
            }
            Object grossAmountValue = row.get("gross_amount");
            if (grossAmountValue == null
                    || allocationDeltaTotal.compareTo(new BigDecimal(String.valueOf(grossAmountValue))) != 0) {
                throw invalid("Posted charge does not match its bed allocation; financial review is required");
            }
            previousAmountsByCycle.put(cycleId, currentAmounts);
            previousSecondsByCycle.put(cycleId, currentSeconds);
        }
        Map<UUID, BigDecimal> ratesByAssignment = new HashMap<>();
        billedAmountsByAssignment.forEach((assignmentId, billedAmount) -> {
            BigDecimal occupiedSeconds = occupiedSecondsByAssignment.getOrDefault(assignmentId, BigDecimal.ZERO);
            if (occupiedSeconds.signum() == 0) {
                if (billedAmount.signum() > 0) {
                    throw invalid("Posted accommodation charge has no bed duration; financial review is required");
                }
                return;
            }
            ratesByAssignment.put(assignmentId, billedAmount.multiply(BigDecimal.valueOf(86_400))
                    .divide(occupiedSeconds, 4, RoundingMode.HALF_UP));
        });
        return Map.copyOf(ratesByAssignment);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> preview(UUID id) {
        if (!auth.hasRole("HOSPITAL_OWNER"))
            auth.requireAnyPermission("PATIENT_BILL_VIEW", "RECEP_ADMISSION_VIEW", "IPD_ADMISSION_VIEW");
        var a = admission(id, false);
        boolean finalized = a.get("discharge_at") != null;
        Instant asOf = finalized ? ((Timestamp) a.get("discharge_at")).toInstant() : Instant.now();
        var result = new LinkedHashMap<String, Object>();
        result.put("admissionId", id);
        result.put("asOf", asOf);
        result.put("finalCalculation", finalized);
        var prices = jdbc.queryForList("select * from ipd_admission_pricing where admission_id=?", id);
        result.put("admissionPrice", prices.isEmpty() ? null : prices.getFirst());
        List<String> discrepancies = new ArrayList<>();
        if (prices.isEmpty())
            discrepancies.add("ADMISSION_TARIFF_SNAPSHOT_MISSING");
        Calculation calculation = null;
        try {
            calculation = finalized
                    ? calculate(id, a)
                    : calculateAt(id, a, asOf, true, gracePeriod(a));
        } catch (BusinessValidationException ex) {
            discrepancies.add(ex.getMessage());
        }
        result.put("accommodation", calculation);

        BigDecimal postedIpdCharges = jdbc.queryForObject("""
                select coalesce(sum(gross_amount),0) from patient_charges
                where admission_id=? and status in ('ACTIVE','BILLED')
                """, BigDecimal.class, id);
        BigDecimal postedOccupancyCharges = jdbc.queryForObject("""
                select coalesce(sum(c.gross_amount),0)
                from ipd_charge_sources s join patient_charges c on c.id=s.patient_charge_id
                where s.admission_id=? and s.source_key like 'ACCOMMODATION_CYCLE:%'
                  and c.status in ('ACTIVE','BILLED')
                """, BigDecimal.class, id);
        result.put("postedIpdCharges", postedIpdCharges);
        result.put("postedOccupancyCharges", postedOccupancyCharges);

        String currency = calculation == null
                ? (prices.isEmpty() ? null : String.valueOf(prices.getFirst().get("currency_code")).trim())
                : calculation.currency();
        BigDecimal successfulPayments = currency == null ? null : successfulAllocatedPayments(id, currency);
        BigDecimal processedRefunds = currency == null ? null : processedAllocatedRefunds(id, currency);
        result.put("currency", currency);
        result.put("successfullyAllocatedPayments", successfulPayments);
        result.put("processedRefunds", processedRefunds);

        BigDecimal estimatedUnpostedOccupancy = null;
        BigDecimal estimatedIpdTotal = null;
        BigDecimal estimatedOutstanding = null;
        if (calculation != null && successfulPayments != null && processedRefunds != null) {
            estimatedUnpostedOccupancy = calculation.total().subtract(postedOccupancyCharges);
            if (estimatedUnpostedOccupancy.signum() < 0) {
                discrepancies.add("POSTED_OCCUPANCY_EXCEEDS_CALCULATED_OCCUPANCY");
                estimatedUnpostedOccupancy = null;
            } else {
                estimatedIpdTotal = postedIpdCharges.add(estimatedUnpostedOccupancy);
                estimatedOutstanding = estimatedIpdTotal.subtract(successfulPayments).add(processedRefunds);
            }
        }
        result.put("estimatedUnpostedOccupancyCharges", estimatedUnpostedOccupancy);
        result.put("estimatedIpdTotal", estimatedIpdTotal);
        result.put("estimatedOutstanding", estimatedOutstanding);
        result.put("discrepancies", discrepancies);
        result.put("ready", discrepancies.isEmpty());
        return result;
    }

    private Calculation calculate(UUID id, Map<String, Object> a) {
        return calculate(id, a, true);
    }

    private Calculation calculate(UUID id, Map<String, Object> a, boolean applyPackages) {
        Instant dischargeAt = ((Timestamp) a.get("discharge_at")).toInstant();
        Object graceValue = a.get("ipd_partial_grace_minutes");
        int graceMinutes = graceValue instanceof Number number ? number.intValue() : 120;
        Duration gracePeriod = Duration.ofMinutes(graceMinutes);
        var segments = occupancySegments(id, dischargeAt);
        String storedPolicy = occupancySourcePolicy(id);
        if (LEGACY_OCCUPANCY_POLICY.equals(storedPolicy)) {
            return IpdAccommodationCalculator.calculateLegacy(
                    ((Timestamp) a.get("admitted_at")).toInstant(), dischargeAt,
                    applyPackages ? packageAccommodation.apply(id, segments) : segments, gracePeriod);
        }
        if (storedPolicy != null && !HOURLY_OCCUPANCY_POLICY.equals(storedPolicy))
            throw invalid("Occupancy charges use an unsupported calculation policy; financial review is required");
        return calculateSegments(segments, dischargeAt, applyPackages, gracePeriod, id);
    }

    private Duration gracePeriod(Map<String, Object> admission) {
        Object graceValue = admission.get("ipd_partial_grace_minutes");
        int graceMinutes = graceValue instanceof Number number ? number.intValue() : 120;
        return Duration.ofMinutes(Math.max(0, graceMinutes));
    }

    private Calculation calculateAt(UUID id, Map<String, Object> admission, Instant occupancyEnd,
            boolean applyPackages, Duration gracePeriod) {
        List<Segment> segments = occupancySegments(id, occupancyEnd);
        String storedPolicy = occupancySourcePolicy(id);
        if (LEGACY_OCCUPANCY_POLICY.equals(storedPolicy)) {
            return IpdAccommodationCalculator.calculateLegacy(
                    ((Timestamp) admission.get("admitted_at")).toInstant(), occupancyEnd,
                    applyPackages ? packageAccommodation.apply(id, segments) : segments, gracePeriod);
        }
        if (storedPolicy != null && !HOURLY_OCCUPANCY_POLICY.equals(storedPolicy)) {
            throw invalid("Occupancy charges use an unsupported calculation policy; financial review is required");
        }
        return calculateSegments(segments, occupancyEnd, applyPackages, gracePeriod, id);
    }

    private List<Segment> occupancySegments(UUID id, Instant occupancyEnd) {
        return jdbc.query("""
                select id,ipd_tariff_version_id,assigned_at,released_at,ipd_daily_tariff,ipd_currency_code
                from bed_assignments where admission_id=? order by assigned_at,id
                """, (rs, n) -> new Segment(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class),
                rs.getTimestamp(3) == null ? null : rs.getTimestamp(3).toInstant(),
                rs.getTimestamp(4) == null ? occupancyEnd : rs.getTimestamp(4).toInstant(),
                rs.getBigDecimal(5), rs.getString(6) == null ? null : rs.getString(6).trim()), id);
    }

    private Calculation calculateSegments(List<Segment> segments, Instant occupancyEnd,
            boolean applyPackages, Duration gracePeriod, UUID id) {
        Instant occupancyStart = segments.isEmpty() ? null : segments.getFirst().start();
        return IpdAccommodationCalculator.calculate(occupancyStart, occupancyEnd,
                applyPackages ? packageAccommodation.apply(id, segments) : segments,
                gracePeriod);
    }

    private String occupancySourcePolicy(UUID admission) {
        List<String> policies = jdbc.query("""
                select calculation->>'policy' from ipd_charge_sources
                where admission_id=? and source_key like 'ACCOMMODATION_CYCLE:%'
                """, (rs, row) -> rs.getString(1), admission);
        if (policies.isEmpty())
            return null;
        Set<String> unique = new HashSet<>(policies);
        if (unique.size() != 1)
            throw invalid("Occupancy charges contain mixed calculation policies; financial review is required");
        String policy = unique.iterator().next();
        return policy == null ? LEGACY_OCCUPANCY_POLICY : policy;
    }

    private BigDecimal successfulAllocatedPayments(UUID admission, String currency) {
        return jdbc.queryForObject("""
                select coalesce(sum(p.amount),0)
                from patient_payments p
                where upper(coalesce(p.status,'')) in ('SUCCESS','COMPLETED') and p.paid_at is not null
                  and trim(p.currency_code)=?
                  and exists(
                    select 1 from patient_bill_items i join patient_charges c on c.id=i.patient_charge_id
                    where i.patient_bill_id=p.patient_bill_id and c.admission_id=?
                  )
                """, BigDecimal.class, currency, admission);
    }

    private BigDecimal processedAllocatedRefunds(UUID admission, String currency) {
        return jdbc.queryForObject("""
                select coalesce(sum(r.amount),0)
                from patient_refunds r join patient_payments p on p.id=r.patient_payment_id
                where upper(coalesce(r.status,''))='PROCESSED'
                  and upper(coalesce(p.status,'')) in ('SUCCESS','COMPLETED') and p.paid_at is not null
                  and trim(p.currency_code)=?
                  and exists(
                    select 1 from patient_bill_items i join patient_charges c on c.id=i.patient_charge_id
                    where i.patient_bill_id=p.patient_bill_id and c.admission_id=?
                  )
                """, BigDecimal.class, currency, admission);
    }

    @Transactional
    public List<Map<String, Object>> postCharges(UUID id) {
        auth.requirePermission("PATIENT_CHARGE_CREATE");
        return postFinalCharges(id);
    }

    @Transactional
    public void postFinalChargesForDischarge(UUID id) {
        auth.requirePermission("PATIENT_BILL_CREATE");
        postFinalCharges(id);
    }

    private List<Map<String, Object>> postFinalCharges(UUID id) {
        var a = withDischargeCutoff(id, admission(id, true));
        if (a.get("discharge_at") == null)
            throw invalid("Final occupancy charges require the authoritative discharge timestamp");
        var prices = jdbc.queryForList("select * from ipd_admission_pricing where admission_id=?", id);
        if (prices.isEmpty())
            throw invalid("Admission tariff snapshot is missing; do not infer historical prices");
        var locked = prices.getFirst();
        Calculation calculation = calculate(id, a);
        if (!calculation.currency().equals(String.valueOf(locked.get("currency_code")).trim()))
            throw invalid("Admission and occupancy currencies differ");
        charge(a, id, "ADMISSION", (BigDecimal) locked.get("amount"), Map.of("tariff", locked));
        for (var cycle : calculation.cycles()) {
            String sourceKey = "ACCOMMODATION_CYCLE:" + cycle.number();
            BigDecimal alreadyPosted = postedOccupancyForCycle(id, cycle.number());
            if (alreadyPosted.compareTo(cycle.amount()) > 0) {
                throw invalid("Posted occupancy exceeds the final calculation; financial review is required");
            }
            BigDecimal remainder = cycle.amount().subtract(alreadyPosted);
            if (alreadyPosted.signum() == 0) {
                charge(a, id, sourceKey, cycle.amount(),
                        Map.of("policy", calculation.policy(), "cycle", cycle,
                                "packages", jdbc.queryForList(
                                        "select * from ipd_package_activations where admission_id=?", id)));
            } else if (remainder.signum() > 0) {
                charge(a, id, sourceKey + ":SETTLEMENT", remainder,
                        Map.of("policy", calculation.policy(), "cycle", cycle,
                                "packages", jdbc.queryForList(
                                        "select * from ipd_package_activations where admission_id=?", id)));
            }
        }
        UUID billId = admissionBillId(id);
        List<UUID> unbilledChargeIds = jdbc.query("""
                select c.id
                from ipd_charge_sources s
                join patient_charges c on c.id=s.patient_charge_id
                where s.admission_id=? and c.status='ACTIVE'
                  and not exists(
                    select 1 from patient_bill_items i where i.patient_charge_id=c.id
                  )
                order by s.source_key
                """, (rs, row) -> rs.getObject(1, UUID.class), id);
        if (!unbilledChargeIds.isEmpty()) {
            patientBills.appendIpdCharges(billId, id, unbilledChargeIds);
        }
        audit.record(AuditService.AuditEntry.of("IPD", "POST_LOCKED_CHARGES", "Admission", id)
                .withOrganization((UUID) a.get("organization_id")));
        return jdbc.queryForList(
                "select s.*,c.gross_amount,c.status from ipd_charge_sources s join patient_charges c on c.id=s.patient_charge_id where s.admission_id=? order by s.source_key",
                id);
    }

    @Transactional
    public Map<String, Object> accrueCharges(UUID id) {
        auth.requirePermission("PATIENT_BILL_CREATE");
        var a = admission(id, true);
        if (a.get("discharge_at") != null || !"ADMITTED".equals(String.valueOf(a.get("status"))) ) {
            throw invalid("Only an active admission can post accrued occupancy charges");
        }
        var prices = jdbc.queryForList("select * from ipd_admission_pricing where admission_id=?", id);
        if (prices.isEmpty()) {
            throw invalid("Admission tariff snapshot is missing; do not infer historical prices");
        }
        var locked = prices.getFirst();
        Instant asOf = Instant.now();
        Calculation calculation = calculateAt(id, a, asOf, true, gracePeriod(a));
        if (!calculation.currency().equals(String.valueOf(locked.get("currency_code")).trim())) {
            throw invalid("Admission and occupancy currencies differ");
        }

        UUID billId = admissionBillId(id);
        List<UUID> accruedChargeIds = new ArrayList<>();
        BigDecimal newlyPostedOccupancy = BigDecimal.ZERO;
        for (Cycle cycle : calculation.cycles()) {
            if (!cycle.end().equals(cycle.start().plusSeconds(86_400))) {
                continue;
            }
            BigDecimal alreadyPosted = postedOccupancyForCycle(id, cycle.number());
            if (alreadyPosted.compareTo(cycle.amount()) > 0) {
                throw invalid("Posted occupancy exceeds the current calculation; financial review is required");
            }
            BigDecimal delta = cycle.amount().subtract(alreadyPosted);
            if (delta.signum() <= 0) {
                continue;
            }

            String sourcePrefix = "ACCOMMODATION_CYCLE:" + cycle.number() + ":ACCRUAL:";
            Integer sequence = jdbc.queryForObject(
                    "select count(*) from ipd_charge_sources where admission_id=? and source_key like ?",
                    Integer.class, id, sourcePrefix + "%");
            String sourceKey = sourcePrefix + (sequence + 1);
            Map<String, Object> snapshot = Map.of(
                    "policy", calculation.policy(),
                    "cycle", cycle,
                    "asOf", asOf,
                    "cumulativeAmount", cycle.amount(),
                    "previouslyPostedAmount", alreadyPosted,
                    "accruedAmount", delta);
            accruedChargeIds.add(charge(a, id, sourceKey, delta, snapshot));
            newlyPostedOccupancy = newlyPostedOccupancy.add(delta);
        }

        PatientBillResponse bill = accruedChargeIds.isEmpty()
                ? patientBills.get(billId)
                : patientBills.appendIpdCharges(billId, id, accruedChargeIds);
        if (!accruedChargeIds.isEmpty()) {
            audit.record(AuditService.AuditEntry.of("IPD", "POST_ACCRUED_OCCUPANCY",
                    "Admission", id).withOrganization((UUID) a.get("organization_id")));
        }

        BigDecimal postedOccupancy = jdbc.queryForObject("""
                select coalesce(sum(c.gross_amount),0)
                from ipd_charge_sources s join patient_charges c on c.id=s.patient_charge_id
                where s.admission_id=? and s.source_key like 'ACCOMMODATION_CYCLE:%'
                  and c.status in ('ACTIVE','BILLED')
                """, BigDecimal.class, id);
        BigDecimal postedIpd = jdbc.queryForObject("""
                select coalesce(sum(gross_amount),0) from patient_charges
                where admission_id=? and status in ('ACTIVE','BILLED')
                """, BigDecimal.class, id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("admissionId", id);
        result.put("asOf", asOf);
        result.put("bill", bill);
        result.put("billId", bill.id());
        result.put("newlyPostedOccupancyCharges", newlyPostedOccupancy);
        result.put("currentAccruedOccupancyCharges", postedOccupancy);
        result.put("postedIpdCharges", postedIpd);
        result.put("balanceDue", bill.outstandingAmount());
        return result;
    }

    private UUID admissionBillId(UUID admission) {
        List<UUID> billIds = jdbc.query("""
                select distinct b.id
                from ipd_charge_sources s
                join patient_bill_items i on i.patient_charge_id=s.patient_charge_id
                join patient_bills b on b.id=i.patient_bill_id
                where s.admission_id=? and s.source_key='ADMISSION' and b.status='ISSUED'
                """, (rs, row) -> rs.getObject(1, UUID.class), admission);
        if (billIds.size() != 1) {
            throw invalid("An issued admission invoice is required before occupancy can be posted");
        }
        return billIds.getFirst();
    }

    private BigDecimal postedOccupancyForCycle(UUID admission, int cycleNumber) {
        String sourceKey = "ACCOMMODATION_CYCLE:" + cycleNumber;
        return jdbc.queryForObject("""
                select coalesce(sum(c.gross_amount),0)
                from ipd_charge_sources s join patient_charges c on c.id=s.patient_charge_id
                where s.admission_id=? and (s.source_key=? or s.source_key like ?)
                """, BigDecimal.class, admission, sourceKey, sourceKey + ":%");
    }

    private UUID charge(Map<String, Object> a, UUID admission, String key, BigDecimal amount, Object calculation) {
        var existing = jdbc.queryForList(
                "select c.gross_amount from ipd_charge_sources s join patient_charges c on c.id=s.patient_charge_id where s.admission_id=? and s.source_key=?",
                admission, key);
        if (!existing.isEmpty()) {
            if (amount.compareTo((BigDecimal) existing.getFirst().get("gross_amount")) != 0)
                throw invalid(
                        "Existing charge differs from recalculated locked occupancy; use financial adjustment review");
            return jdbc.queryForObject(
                    "select s.patient_charge_id from ipd_charge_sources s where s.admission_id=? and s.source_key=?",
                    UUID.class, admission, key);
        }
        UUID service = billingIdentity(a,
                key.equals("ADMISSION") ? "ADMISSION" : key.startsWith("PACKAGE:") ? "PACKAGE" : "ACCOMMODATION");
        UUID id = UUID.randomUUID();
        Timestamp incurred = Timestamp.from(Instant.now());
        if ("ADMISSION".equals(key))
            incurred = (Timestamp) a.get("admitted_at");
        else if (calculation instanceof Map<?, ?> map && map.get("cycle") instanceof Cycle cycle)
            incurred = Timestamp.from(cycle.start());
        else if (calculation instanceof Map<?, ?> map && map.get("activated_at") instanceof Timestamp activated)
            incurred = activated;
        jdbc.update(
                """
                        insert into patient_charges(id,organization_id,branch_id,patient_id,service_id,admission_id,quantity,unit_price,gross_amount,charge_date,status,created_by,created_at,updated_at)
                        values(?,?,?,?,?,?,1,?,?,?,'ACTIVE',?,now(),now())
                        """,
                id, a.get("organization_id"), a.get("branch_id"), a.get("patient_id"), service, admission, amount,
                amount, incurred, auth.currentUserId());
        jdbc.update(
                "insert into ipd_charge_sources(id,admission_id,source_key,patient_charge_id,calculation) values(?,?,?,?,?::jsonb)",
                UUID.randomUUID(), admission, key, id, json.writeValueAsString(calculation));
        return id;
    }

    @Transactional
    public void postPackageActivation(UUID admission, Map<String, Object> activation) {
        auth.requirePermission("IPD_PACKAGE_ACTIVATE");
        var a = admission(admission, true);
        charge(a, admission, "PACKAGE:" + activation.get("id"), (BigDecimal) activation.get("amount"), activation);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> cancellationPreview(UUID admission, UUID activation) {
        var a = admission(admission, false);
        var packages = jdbc.queryForList("select * from ipd_package_activations where id=? and admission_id=?",
                activation, admission);
        if (packages.isEmpty())
            throw invalid("Package activation unavailable");
        var p = packages.getFirst();
        BigDecimal accommodation = BigDecimal.ZERO;
        if (Boolean.TRUE.equals(p.get("includes_accommodation"))) {
            // shortcut: require closed occupancy; add a provisional settlement workflow
            // before supporting active-stay accommodation cancellation.
            if (a.get("discharge_at") == null)
                throw invalid(
                        "Cancellation rent reconciliation requires completed authoritative occupancy; active-stay cancellation posting remains review-required");
            accommodation = calculate(admission, a, false).total().subtract(calculate(admission, a, true).total());
        }
        BigDecimal services = jdbc.queryForObject(
                "select coalesce(sum(quantity*locked_unit_tariff),0) from ipd_package_consumption where activation_id=?",
                BigDecimal.class, activation);
        BigDecimal delivered = accommodation.add(services),
                difference = delivered.subtract((BigDecimal) p.get("amount"));
        var invoices = jdbc.queryForList(
                """
                        select b.id,b.status,b.grand_total,b.paid_amount,b.outstanding_amount from ipd_charge_sources s
                        join patient_bill_items i on i.patient_charge_id=s.patient_charge_id join patient_bills b on b.id=i.patient_bill_id
                        where s.admission_id=? and s.source_key=? and b.status='ISSUED'
                        """,
                admission, "PACKAGE:" + activation);
        if (invoices.size() != 1)
            throw invalid(
                    "Package cancellation requires one issued package invoice; financial history will be corrected using an append-only note");
        return Map.of("activationId", activation, "deliveredAccommodation", accommodation, "deliveredServices",
                services, "packageAmount", p.get("amount"),
                "adjustment", difference, "adjustmentExact", difference.toPlainString(), "invoice", invoices.getFirst(),
                "refundPolicy",
                "Any credit balance requires the existing authorized refund workflow; no automatic refund.");
    }

    private UUID billingIdentity(Map<String, Object> a, String kind) {
        return identities.require((UUID) a.get("organization_id"), (UUID) a.get("branch_id"), kind);
    }

    public record AdmissionBillingResult(String billingStatus, UUID billId, String billNumber,
            BigDecimal totalCharges, BigDecimal paidAmount, BigDecimal outstandingAmount,
            String paymentStatus, UUID receiptId, String receiptNumber, boolean financialReviewRequired) {
        public static AdmissionBillingResult pendingReview() {
            return new AdmissionBillingResult("PENDING_FINANCIAL_REVIEW", null, null, null, null, null, null, null,
                    null, true);
        }

        public static AdmissionBillingResult billed(PatientBillResponse bill) {
            return new AdmissionBillingResult("BILLED", bill.id(), bill.billNumber(), bill.grandTotal(),
                    bill.paidAmount(), bill.outstandingAmount(), "UNPAID", null, null, false);
        }

        public static AdmissionBillingResult billed(UUID billId, String billNumber, BigDecimal totalCharges,
                BigDecimal paidAmount, BigDecimal outstandingAmount) {
            return new AdmissionBillingResult("BILLED", billId, billNumber, totalCharges, paidAmount,
                    outstandingAmount, "UNPAID", null, null, false);
        }

        public static AdmissionBillingResult paid(UUID billId, String billNumber, BigDecimal totalCharges,
                BigDecimal paidAmount, BigDecimal outstandingAmount, String paymentStatus,
                UUID receiptId, String receiptNumber) {
            return new AdmissionBillingResult("BILLED", billId, billNumber, totalCharges, paidAmount,
                    outstandingAmount, paymentStatus, receiptId, receiptNumber, false);
        }
    }

    @Transactional
    public AdmissionBillingResult postAdmission(com.hms.modules.ipd.entity.Admission admission,
            Map<String, Object> snapshot) {
        return postAdmission(admission, snapshot, null);
    }

    @Transactional
    public AdmissionBillingResult postAdmission(com.hms.modules.ipd.entity.Admission admission,
            Map<String, Object> snapshot, AdmissionRequest request) {
        // Invoked only inside the authorized canonical admission creation transaction.
        UUID chargeId = charge(admission(admission.getId(), true), admission.getId(), "ADMISSION",
                (BigDecimal) snapshot.get("amount"), Map.of("tariff", snapshot));
        var existingBills = jdbc.queryForList("""
                select distinct b.id,b.status
                from ipd_charge_sources s
                join patient_bill_items i on i.patient_charge_id=s.patient_charge_id
                join patient_bills b on b.id=i.patient_bill_id
                where s.admission_id=? and s.source_key='ADMISSION'
                """, admission.getId());
        if (!existingBills.isEmpty()) {
            UUID existingBillId = (UUID) existingBills.getFirst().get("id");
            var existingBill = jdbc.queryForMap("""
                    select id,bill_number,grand_total,paid_amount,outstanding_amount
                    from patient_bills where id=?
                    """, existingBillId);
            return AdmissionBillingResult.billed(existingBillId, (String) existingBill.get("bill_number"),
                    (BigDecimal) existingBill.get("grand_total"), (BigDecimal) existingBill.get("paid_amount"),
                    (BigDecimal) existingBill.get("outstanding_amount"));
        }
        var bill = patientBills.create(new PatientBillCreateRequest(
                admission.getPatientId(), List.of(chargeId), null, admission.getId(), null, null, null, null, null));
        bill = patientBills.issue(bill.id());
        String choice = request == null || request.paymentChoice() == null || request.paymentChoice().isBlank()
                ? "PAY_LATER"
                : request.paymentChoice().trim().toUpperCase(java.util.Locale.ROOT);
        if (!"PAY_NOW".equals(choice) && !"PAY_LATER".equals(choice))
            throw invalid("Choose Pay Now or Pay Later for the admission bill");
        if ("PAY_LATER".equals(choice)) {
            if (request != null && (request.paymentMethodId() != null || request.amountReceived() != null))
                throw invalid("Payment method and amount are only accepted for Pay Now");
            return AdmissionBillingResult.billed(bill);
        }
        if (request == null || request.paymentMethodId() == null)
            throw invalid("A payment method is required for Pay Now");
        BigDecimal amount = request.amountReceived();
        if (amount == null || amount.signum() <= 0)
            throw invalid("A valid amount received is required for Pay Now");
        if (amount.compareTo(bill.outstandingAmount()) > 0)
            throw invalid("Admission advance cannot exceed the issued admission bill outstanding amount");
        var payment = patientPayments.create(bill.id(), new PatientPaymentRequest(
                request.paymentMethodId(), amount, String.valueOf(snapshot.get("currency_code")).trim(), null));
        var receipt = patientReceipts.findByPatientPaymentId(payment.id()).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Payment was recorded without generating its receipt"));
        var settledBill = jdbc.queryForMap("""
                select bill_number,grand_total,paid_amount,outstanding_amount
                from patient_bills where id=?
                """, bill.id());
        return AdmissionBillingResult.paid(bill.id(), (String) settledBill.get("bill_number"),
                (BigDecimal) settledBill.get("grand_total"), (BigDecimal) settledBill.get("paid_amount"),
                (BigDecimal) settledBill.get("outstanding_amount"), payment.status(),
                receipt.getId(), receipt.getReceiptNumber());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> reconciliation(UUID id) {
        if (!auth.hasRole("HOSPITAL_OWNER"))
            auth.requireAnyPermission("PATIENT_BILL_VIEW", "PATIENT_PAYMENT_VIEW");
        return reconciliationData(id);
    }

    @Transactional(readOnly = true)
    public boolean settlementReadyForDischarge(UUID id) {
        return dischargeSettlement(id).settled();
    }

    @Transactional(readOnly = true)
    public PatientFinancialSummaryResponse patientFinancialSummary(UUID patientId) {
        if (!auth.hasRole("HOSPITAL_OWNER"))
            auth.requireAnyPermission("PATIENT_BILL_VIEW", "PATIENT_PAYMENT_VIEW");
        UUID organizationId = auth.requireOrganizationId();
        UUID branchId = auth.requireBranchId();
        List<Map<String, Object>> patients = jdbc.queryForList("""
                select id as patient_id, organization_id, branch_id
                from patients
                where id=? and organization_id=? and branch_id=?
                """, patientId, organizationId, branchId);
        if (patients.isEmpty()) {
            throw new ResourceNotFoundException("PATIENT_NOT_FOUND", "Patient not found");
        }
        List<String> discrepancies = new ArrayList<>();
        Map<String, Object> patientScope = Map.of(
                "patient_id", patientId,
                "organization_id", organizationId,
                "branch_id", branchId);
        PatientWideSettlement summary = patientWideSettlement(patientScope, discrepancies);
        return new PatientFinancialSummaryResponse(
                patientId, summary.billed(), summary.paid(), summary.outstanding(), summary.refunds(),
                summary.advanceReceived(), summary.unappliedAdvance(),
                summary.departments().stream()
                        .map(department -> new PatientFinancialSummaryResponse.DepartmentTotal(
                                department.department(), department.billedAmount(), department.paidAmount(),
                                department.outstandingAmount(), department.refundAmount()))
                        .toList(),
                summary.invoices(), List.copyOf(discrepancies));
    }

    @Transactional(readOnly = true)
    public DischargeSettlement dischargeSettlement(UUID id) {
        Map<String, Object> result = reconciliationData(id);
        return new DischargeSettlement(
                (BigDecimal) result.get("totalIpdBill"),
                (BigDecimal) result.get("totalPaid"),
                (BigDecimal) result.get("outstanding"),
                (String) result.get("paymentStatus"),
                (String) result.get("billingClearanceStatus"),
                (String) result.get("settlementStatus"),
                Boolean.TRUE.equals(result.get("dischargeSettled")),
                (String) result.get("billingReason"),
                (BigDecimal) result.get("totalPatientBill"),
                (BigDecimal) result.get("totalRefund"),
                (BigDecimal) result.get("advanceReceived"),
                (BigDecimal) result.get("unappliedAdvance"),
                ((List<?>) result.get("departmentBalances")).stream()
                        .map(DischargeDepartmentBalance.class::cast).toList(),
                ((List<?>) result.get("outstandingInvoices")).stream()
                        .map(DischargeInvoiceBalance.class::cast).toList());
    }

    private BigDecimal departmentPaid(UUID admissionId, String department) {
        boolean laboratory = "LABORATORY".equals(department);
        return jdbc.queryForObject(laboratory ? """
                select coalesce((
                    select sum(p.amount)
                    from patient_payments p
                    join patient_bills b on b.id=p.patient_bill_id
                    where upper(coalesce(p.status,'')) in ('SUCCESS','COMPLETED') and p.paid_at is not null
                      and exists (
                        select 1 from patient_bill_items i
                        join patient_charges c on c.id=i.patient_charge_id
                        where i.patient_bill_id=b.id and c.admission_id=? and c.laboratory_order_item_id is not null
                      )
                ),0) - coalesce((
                    select sum(r.amount)
                    from patient_refunds r
                    join patient_payments p on p.id=r.patient_payment_id
                    join patient_bills b on b.id=p.patient_bill_id
                    where upper(coalesce(r.status,''))='PROCESSED'
                      and exists (
                        select 1 from patient_bill_items i
                        join patient_charges c on c.id=i.patient_charge_id
                        where i.patient_bill_id=b.id and c.admission_id=? and c.laboratory_order_item_id is not null
                      )
                ),0)
                """ : """
                select coalesce((
                    select sum(p.amount)
                    from patient_payments p
                    join patient_bills b on b.id=p.patient_bill_id
                    where upper(coalesce(p.status,'')) in ('SUCCESS','COMPLETED') and p.paid_at is not null
                      and exists (
                        select 1 from patient_bill_items i
                        join patient_charges c on c.id=i.patient_charge_id
                        where i.patient_bill_id=b.id and c.admission_id=? and c.radiology_order_id is not null
                      )
                ),0) - coalesce((
                    select sum(r.amount)
                    from patient_refunds r
                    join patient_payments p on p.id=r.patient_payment_id
                    join patient_bills b on b.id=p.patient_bill_id
                    where upper(coalesce(r.status,''))='PROCESSED'
                      and exists (
                        select 1 from patient_bill_items i
                        join patient_charges c on c.id=i.patient_charge_id
                        where i.patient_bill_id=b.id and c.admission_id=? and c.radiology_order_id is not null
                      )
                ),0)
                """, BigDecimal.class, admissionId, admissionId);
    }

    private Map<String, Object> reconciliationData(UUID id) {
        var admission = admission(id, false);
        var billingAdmission = withDischargeCutoff(id, admission);
        var currencies = jdbc.queryForList("""
                select currency_code from ipd_admission_pricing where admission_id=?
                union select currency_code from ipd_package_activations where admission_id=?
                """, String.class, id, id);
        String expectedCurrency = currencies.size() == 1 && currencies.getFirst() != null
                ? currencies.getFirst().trim()
                : null;
        var charges = jdbc.queryForList("""
                select id,status,gross_amount
                from patient_charges
                where admission_id=? and laboratory_order_item_id is null and radiology_order_id is null
                order by charge_date
                """, id);
        var bills = jdbc.queryForList(
                """
                        select distinct b.id,b.bill_number,b.status,b.grand_total,b.paid_amount,b.outstanding_amount,
                          (select coalesce(sum(p.amount),0) from patient_payments p where p.patient_bill_id=b.id
                            and upper(coalesce(p.status,'')) in ('SUCCESS','COMPLETED') and p.paid_at is not null and p.amount>0
                            and ? is not null and trim(p.currency_code)=?) as ledger_paid,
                          (select coalesce(sum(r.amount),0) from patient_refunds r join patient_payments p on p.id=r.patient_payment_id
                            where p.patient_bill_id=b.id and upper(coalesce(r.status,''))='PROCESSED') as ledger_refunded
                        from patient_bills b join patient_bill_items i on i.patient_bill_id=b.id join patient_charges c on c.id=i.patient_charge_id
                        where c.admission_id=? and c.laboratory_order_item_id is null and c.radiology_order_id is null
                        order by b.bill_number
                        """,
                expectedCurrency, expectedCurrency, id);
        var paymentRecords = jdbc.queryForList(
                """
                        select p.status,p.amount,p.paid_at,p.currency_code,
                          exists(select 1 from patient_payment_transactions t where t.patient_payment_id=p.id
                            and upper(coalesce(t.status,''))='FAILED') as has_failed_transaction,
                          exists(select 1 from patient_payment_transactions t where t.patient_payment_id=p.id
                            and upper(coalesce(t.status,'')) in ('REVERSED','REFUNDED')) as has_reversed_transaction,
                          exists(select 1 from patient_payment_transactions t where t.patient_payment_id=p.id
                            and upper(coalesce(t.status,'')) not in ('PENDING','SUCCESS','COMPLETED','FAILED','REVERSED','REFUNDED')) as has_unknown_transaction,
                          exists(select 1 from patient_refunds r where r.patient_payment_id=p.id
                            and upper(coalesce(r.status,'')) in ('REQUESTED','APPROVED')) as has_pending_refund,
                          exists(select 1 from patient_refunds r where r.patient_payment_id=p.id
                            and upper(coalesce(r.status,''))='PROCESSED') as has_processed_refund,
                          exists(select 1 from patient_refunds r where r.patient_payment_id=p.id
                            and upper(coalesce(r.status,'')) not in ('REQUESTED','APPROVED','PROCESSED','REJECTED')) as has_unknown_refund
                        from patient_payments p
                        where exists(select 1 from patient_bill_items i join patient_charges c on c.id=i.patient_charge_id
                            where i.patient_bill_id=p.patient_bill_id
                              and c.admission_id=?
                              and c.laboratory_order_item_id is null and c.radiology_order_id is null)
                        """,
                id);
        List<String> discrepancies = new ArrayList<>();
        if (billingAdmission.get("discharge_at") == null)
            discrepancies.add("FINAL_DISCHARGE_TIMESTAMP_PENDING");
        if (currencies.size() != 1)
            discrepancies.add("IPD_FINANCIAL_CURRENCY_MISMATCH");
        else {
            if (billingAdmission.get("discharge_at") != null) {
                try {
                    Calculation expected = calculate(id, billingAdmission);
                    BigDecimal posted = jdbc.queryForObject(
                            "select coalesce(sum(c.gross_amount),0) from ipd_charge_sources s join patient_charges c on c.id=s.patient_charge_id where s.admission_id=? and s.source_key like 'ACCOMMODATION_CYCLE:%'",
                            BigDecimal.class, id);
                    Integer count = jdbc.queryForObject(
                            "select count(distinct split_part(source_key,':',2)) from ipd_charge_sources where admission_id=? and source_key like 'ACCOMMODATION_CYCLE:%'",
                            Integer.class, id);
                    if (expected.total().compareTo(posted) != 0 || expected.cycles().size() != count)
                        discrepancies.add("OCCUPANCY_CALCULATION_MISMATCH");
                } catch (BusinessValidationException ex) {
                    discrepancies.add(ex.getMessage());
                }
            }
        }
        BigDecimal unapplied = jdbc.queryForObject(
                "select coalesce(sum(case when entry_type='DEPOSIT' then amount when entry_type in ('DEPOSIT_APPLIED','DEPOSIT_REFUND') then -amount else 0 end),0) from ipd_financial_entries where admission_id=?",
                BigDecimal.class, id);
        if (unapplied.signum() != 0)
            discrepancies.add("UNAPPLIED_DEPOSIT_BALANCE");
        if (charges.isEmpty())
            discrepancies.add("NO_POSTED_CHARGES");
        if (charges.stream().anyMatch(c -> !"BILLED".equals(c.get("status"))))
            discrepancies.add("UNBILLED_OR_CANCELLED_CHARGES");
        if (!Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists(select 1 from ipd_charge_sources where admission_id=? and source_key='ADMISSION')",
                Boolean.class, id)))
            discrepancies.add("ADMISSION_CHARGE_MISSING");
        BigDecimal outstanding = BigDecimal.ZERO;
        for (var bill : bills) {
            BigDecimal expected = ((BigDecimal) bill.get("grand_total")).subtract((BigDecimal) bill.get("ledger_paid"))
                    .add((BigDecimal) bill.get("ledger_refunded"));
            BigDecimal notes = jdbc.queryForObject(
                    "select coalesce(sum(case when entry_type='DEBIT_NOTE' then amount when entry_type='CREDIT_NOTE' then -amount else 0 end),0) from ipd_financial_entries where patient_bill_id=?",
                    BigDecimal.class, bill.get("id"));
            expected = expected.add(notes);
            if (expected.compareTo((BigDecimal) bill.get("outstanding_amount")) != 0)
                discrepancies.add("BILL_LEDGER_BALANCE_MISMATCH:" + bill.get("id"));
            if (!"ISSUED".equals(bill.get("status")))
                discrepancies.add("BILL_NOT_ISSUED:" + bill.get("id"));
            outstanding = outstanding.add((BigDecimal) bill.get("outstanding_amount"));
        }
        String paymentStatus = paymentStatus(paymentRecords, expectedCurrency);
        BigDecimal totalIpdBill = bills.stream().map(bill -> (BigDecimal) bill.get("grand_total"))
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, (left, right) -> left.add(right));
        BigDecimal laboratoryBilled = jdbc.queryForObject("""
                select coalesce(sum(grand_total),0)
                from (
                    select distinct b.id,b.grand_total
                    from patient_bills b join patient_bill_items i on i.patient_bill_id=b.id
                    join patient_charges c on c.id=i.patient_charge_id
                    where c.admission_id=? and c.laboratory_order_item_id is not null
                ) department_bills
                """, BigDecimal.class, id);
        BigDecimal laboratoryPaid = departmentPaid(id, "LABORATORY");
        BigDecimal laboratoryOutstanding = jdbc.queryForObject("""
                select coalesce(sum(outstanding_amount),0)
                from (
                    select distinct b.id,b.outstanding_amount
                    from patient_bills b join patient_bill_items i on i.patient_bill_id=b.id
                    join patient_charges c on c.id=i.patient_charge_id
                    where c.admission_id=? and c.laboratory_order_item_id is not null
                      and b.status='ISSUED'
                ) department_bills
                """, BigDecimal.class, id);
        BigDecimal radiologyBilled = jdbc.queryForObject("""
                select coalesce(sum(grand_total),0)
                from (
                    select distinct b.id,b.grand_total
                    from patient_bills b join patient_bill_items i on i.patient_bill_id=b.id
                    join patient_charges c on c.id=i.patient_charge_id
                    where c.admission_id=? and c.radiology_order_id is not null
                ) department_bills
                """, BigDecimal.class, id);
        BigDecimal radiologyPaid = departmentPaid(id, "RADIOLOGY");
        BigDecimal radiologyOutstanding = jdbc.queryForObject("""
                select coalesce(sum(outstanding_amount),0)
                from (
                    select distinct b.id,b.outstanding_amount
                    from patient_bills b join patient_bill_items i on i.patient_bill_id=b.id
                    join patient_charges c on c.id=i.patient_charge_id
                    where c.admission_id=? and c.radiology_order_id is not null
                      and b.status='ISSUED'
                ) department_bills
                """, BigDecimal.class, id);
        PatientWideSettlement patientWide = patientWideSettlement(billingAdmission, discrepancies);
        DischargeSettlement baseSummary = summarizeSettlement(totalIpdBill, patientWide.paid(),
                patientWide.outstanding(), paymentStatus, !bills.isEmpty(), discrepancies.isEmpty(), discrepancies);
        DischargeSettlement summary = new DischargeSettlement(
                baseSummary.totalIpdBill(), baseSummary.totalPaid(), baseSummary.outstandingAmount(),
                baseSummary.paymentStatus(), baseSummary.billingClearanceStatus(),
                baseSummary.settlementStatus(), baseSummary.settled(), baseSummary.reason(),
                patientWide.billed(), patientWide.refunds(), patientWide.advanceReceived(),
                patientWide.unappliedAdvance(), patientWide.departments(), patientWide.dueInvoices());
        boolean ledgerSettled = !bills.isEmpty()
                && patientWide.outstanding().signum() == 0 && discrepancies.isEmpty();
        var result = new LinkedHashMap<String, Object>();
        result.put("admissionId", id);
        result.put("currencyCode", expectedCurrency);
        result.put("charges", charges);
        result.put("bills", bills);
        result.put("outstanding", outstanding);
        result.put("totalIpdBill", totalIpdBill);
        result.put("totalPaid", patientWide.paid());
        result.put("totalPatientBill", patientWide.billed());
        result.put("totalRefund", patientWide.refunds());
        result.put("advanceReceived", patientWide.advanceReceived());
        result.put("unappliedAdvance", patientWide.unappliedAdvance());
        result.put("departmentBalances", patientWide.departments());
        result.put("outstandingInvoices", patientWide.dueInvoices());
        result.put("laboratoryBilled", laboratoryBilled);
        result.put("laboratoryPaid", laboratoryPaid);
        result.put("laboratoryOutstanding", laboratoryOutstanding);
        result.put("radiologyBilled", radiologyBilled);
        result.put("radiologyPaid", radiologyPaid);
        result.put("radiologyOutstanding", radiologyOutstanding);
        result.put("paymentStatus", paymentStatus);
        result.put("billingClearanceStatus", summary.billingClearanceStatus());
        result.put("settlementStatus", summary.settlementStatus());
        result.put("billingReason", summary.reason());
        result.put("discrepancies", discrepancies);
        result.put("settled", ledgerSettled);
        result.put("dischargeSettled", summary.settled());
        return result;
    }

    private PatientWideSettlement patientWideSettlement(
            Map<String, Object> admission, List<String> discrepancies) {
        UUID patientId = (UUID) admission.get("patient_id");
        UUID organizationId = (UUID) admission.get("organization_id");
        UUID branchId = (UUID) admission.get("branch_id");
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select b.id,b.bill_number,b.grand_total,b.outstanding_amount,
                    b.status,
                    case
                        when exists(select 1 from patient_bill_items i join patient_charges c
                            on c.id=i.patient_charge_id where i.patient_bill_id=b.id
                            and c.laboratory_order_item_id is not null)
                         and (exists(select 1 from patient_bill_items i join patient_charges c
                            on c.id=i.patient_charge_id where i.patient_bill_id=b.id
                            and c.radiology_order_id is not null)
                           or exists(select 1 from patient_bill_items i join patient_charges c
                            on c.id=i.patient_charge_id where i.patient_bill_id=b.id
                            and c.admission_id is not null and c.laboratory_order_item_id is null
                            and c.radiology_order_id is null)) then 'MIXED'
                        when exists(select 1 from patient_bill_items i join patient_charges c
                            on c.id=i.patient_charge_id where i.patient_bill_id=b.id
                            and c.radiology_order_id is not null)
                         and exists(select 1 from patient_bill_items i join patient_charges c
                            on c.id=i.patient_charge_id where i.patient_bill_id=b.id
                            and c.admission_id is not null and c.laboratory_order_item_id is null
                            and c.radiology_order_id is null) then 'MIXED'
                        when exists(select 1 from patient_bill_items i join patient_charges c
                            on c.id=i.patient_charge_id where i.patient_bill_id=b.id
                            and c.laboratory_order_item_id is not null) then 'LABORATORY'
                        when exists(select 1 from patient_bill_items i join patient_charges c
                            on c.id=i.patient_charge_id where i.patient_bill_id=b.id
                            and c.radiology_order_id is not null) then 'RADIOLOGY'
                        when exists(select 1 from patient_bill_items i join patient_charges c
                            on c.id=i.patient_charge_id where i.patient_bill_id=b.id
                            and c.admission_id is not null and c.laboratory_order_item_id is null
                            and c.radiology_order_id is null) then 'IPD'
                        when b.appointment_id is not null or exists(select 1 from patient_bill_items i
                            join patient_charges c on c.id=i.patient_charge_id
                            where i.patient_bill_id=b.id and c.opd_visit_id is not null)
                            then 'OPD_CONSULTATION'
                        else 'OPD_CONSULTATION'
                    end department,
                    (select coalesce(sum(p.amount),0) from patient_payments p
                        where p.patient_bill_id=b.id
                          and upper(coalesce(p.status,'')) in ('SUCCESS','COMPLETED')
                          and p.paid_at is not null) ledger_paid,
                    (select coalesce(sum(r.amount),0) from patient_refunds r
                        where r.patient_bill_id=b.id and upper(coalesce(r.status,''))='PROCESSED')
                        ledger_refunded,
                    (select coalesce(sum(case when a.adjustment_type='DEBIT_NOTE' then a.amount
                                              when a.adjustment_type='CREDIT_NOTE' then -a.amount else 0 end),0)
                        from patient_adjustments a where a.patient_bill_id=b.id) adjustments
                from patient_bills b
                where b.patient_id=? and b.organization_id=? and b.branch_id=? and b.status='ISSUED'
                order by b.bill_number,b.id
                """, patientId, organizationId, branchId);
        PatientWideSettlement summary = summarizePatientWideSettlement(rows, discrepancies);
        BigDecimal totalRefund = jdbc.queryForObject("""
                select coalesce(sum(r.amount),0)
                from patient_refunds r
                join patient_bills b on b.id=r.patient_bill_id
                where b.patient_id=? and b.organization_id=? and b.branch_id=?
                  and upper(coalesce(r.status,''))='PROCESSED'
                """, BigDecimal.class, patientId, organizationId, branchId);
        Map<String, Object> advances = jdbc.queryForMap("""
                select coalesce(sum(case when e.entry_type='DEPOSIT' then e.amount else 0 end),0)
                           advance_received,
                       greatest(coalesce(sum(case when e.entry_type='DEPOSIT' then e.amount
                                                  when e.entry_type in ('DEPOSIT_APPLIED','DEPOSIT_REFUND')
                                                  then -e.amount else 0 end),0),0) unapplied_advance
                from ipd_financial_entries e
                join admissions a on a.id=e.admission_id
                where a.patient_id=? and a.organization_id=? and a.branch_id=?
                """, patientId, organizationId, branchId);
        return new PatientWideSettlement(
                summary.billed(), summary.paid(), summary.outstanding(), totalRefund,
                (BigDecimal) advances.get("advance_received"),
                (BigDecimal) advances.get("unapplied_advance"),
                summary.departments(), summary.dueInvoices(), summary.invoices());
    }

    static PatientWideSettlement summarizePatientWideSettlement(
            List<Map<String, Object>> rows, List<String> discrepancies) {
        Map<String, BigDecimal[]> totals = new LinkedHashMap<>();
        List<DischargeInvoiceBalance> dueInvoices = new ArrayList<>();
        List<PatientFinancialSummaryResponse.Invoice> invoices = new ArrayList<>();
        BigDecimal billed = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal outstanding = BigDecimal.ZERO;
        BigDecimal refunds = BigDecimal.ZERO;
        for (Map<String, Object> row : rows) {
            BigDecimal invoiceTotal = (BigDecimal) row.get("grand_total");
            BigDecimal invoicePaid = (BigDecimal) row.get("ledger_paid");
            BigDecimal refund = (BigDecimal) row.get("ledger_refunded");
            BigDecimal adjusted = (BigDecimal) row.get("adjustments");
            BigDecimal calculatedDue = invoiceTotal.subtract(invoicePaid).add(refund).add(adjusted).max(BigDecimal.ZERO);
            BigDecimal persistedDue = (BigDecimal) row.get("outstanding_amount");
            UUID billId = (UUID) row.get("id");
            if (persistedDue == null || calculatedDue.compareTo(persistedDue) != 0) {
                discrepancies.add("PATIENT_BILL_LEDGER_BALANCE_MISMATCH:" + billId);
            }
            String department = String.valueOf(row.get("department"));
            BigDecimal netPaid = invoicePaid.subtract(refund).max(BigDecimal.ZERO);
            invoices.add(new PatientFinancialSummaryResponse.Invoice(
                    billId, String.valueOf(row.get("bill_number")), department,
                    String.valueOf(row.get("status")), invoiceTotal, netPaid, calculatedDue, refund));
            billed = billed.add(invoiceTotal);
            paid = paid.add(netPaid);
            outstanding = outstanding.add(calculatedDue);
            refunds = refunds.add(refund);
            BigDecimal[] departmentTotal = totals.computeIfAbsent(
                    department, key -> new BigDecimal[] {
                            BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO });
            departmentTotal[0] = departmentTotal[0].add(invoiceTotal);
            departmentTotal[1] = departmentTotal[1].add(netPaid);
            departmentTotal[2] = departmentTotal[2].add(calculatedDue);
            departmentTotal[3] = departmentTotal[3].add(refund);
            if (calculatedDue.signum() > 0) {
                dueInvoices.add(new DischargeInvoiceBalance(
                        billId, String.valueOf(row.get("bill_number")), department, calculatedDue));
            }
        }
        List<DischargeDepartmentBalance> departmentBalances = totals.entrySet().stream()
                .map(entry -> new DischargeDepartmentBalance(
                        entry.getKey(), entry.getValue()[0], entry.getValue()[1],
                        entry.getValue()[2], entry.getValue()[3]))
                .toList();
        return new PatientWideSettlement(
                billed, paid, outstanding, refunds, BigDecimal.ZERO, BigDecimal.ZERO,
                departmentBalances, dueInvoices, invoices);
    }

    static String paymentStatus(List<Map<String, Object>> records, String expectedCurrency) {
        if (records.isEmpty())
            return "UNPAID";
        boolean pending = false, failed = false, reversed = false, unverified = false;
        for (var record : records) {
            String status = String.valueOf(record.get("status")).trim().toUpperCase(Locale.ROOT);
            if (flag(record, "has_reversed_transaction") || Set.of("REVERSED", "REFUNDED").contains(status))
                reversed = true;
            if ("FAILED".equals(status) || ("PENDING".equals(status) && flag(record, "has_failed_transaction")))
                failed = true;
            if (flag(record, "has_unknown_refund") || flag(record, "has_unknown_transaction"))
                unverified = true;
            if (flag(record, "has_pending_refund"))
                pending = true;
            if ("PENDING".equals(status) && !flag(record, "has_failed_transaction"))
                pending = true;
            if (Set.of("SUCCESS", "COMPLETED").contains(status)) {
                BigDecimal amount = (BigDecimal) record.get("amount");
                Object paidAt = record.get("paid_at");
                Object currencyValue = record.get("currency_code");
                String currency = currencyValue instanceof String value ? value : null;
                if (amount == null || amount.signum() <= 0 || paidAt == null || expectedCurrency == null
                        || currency == null || !expectedCurrency.equals(currency.trim()))
                    unverified = true;
            } else if (!Set.of("PENDING", "FAILED", "REVERSED", "REFUNDED").contains(status)) {
                unverified = true;
            }
        }
        if (reversed)
            return "REVERSED";
        if (records.stream().anyMatch(record -> flag(record, "has_processed_refund")))
            return "REFUNDED";
        if (failed)
            return "FAILED";
        if (unverified)
            return "UNVERIFIED";
        if (pending)
            return "PENDING";
        return "VERIFIED";
    }

    private static boolean flag(Map<String, Object> values, String key) {
        return Boolean.TRUE.equals(values.get(key));
    }

    static DischargeSettlement summarizeSettlement(BigDecimal totalIpdBill, BigDecimal totalPaid,
            BigDecimal outstanding, String paymentStatus, boolean hasBills, boolean reconciled,
            List<String> discrepancies) {
        boolean trustedPayments = Set.of("VERIFIED", "UNPAID").contains(paymentStatus);
        boolean settled = hasBills && outstanding.signum() == 0 && reconciled && trustedPayments;
        String clearanceStatus = settled ? "BILLING_CLEARED"
                : (trustedPayments && reconciled && outstanding.signum() > 0 ? "BILLING_PENDING"
                        : "BILLING_NOT_CLEARED");
        String settlementStatus = settled ? "SETTLED"
                : ("BILLING_PENDING".equals(clearanceStatus) ? "PENDING" : "NOT_CLEARED");
        String reason = null;
        if (!settled) {
            reason = switch (paymentStatus) {
                case "FAILED" -> "A failed payment must be resolved before discharge.";
                case "REVERSED", "REFUNDED" -> "A reversed or refunded payment prevents discharge.";
                case "UNVERIFIED" -> "A payment could not be verified against its authoritative records.";
                case "PENDING" -> "A payment or refund is still pending verification.";
                default -> outstanding.signum() > 0
                        ? "An outstanding balance remains."
                        : discrepancies.isEmpty() ? "Billing is not fully settled." : discrepancies.getFirst();
            };
        }
        return new DischargeSettlement(totalIpdBill, totalPaid, outstanding, paymentStatus,
                clearanceStatus, settlementStatus, settled, reason, totalIpdBill,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, List.of(), List.of());
    }

    @Transactional
    public void requireSettlement(UUID id) {
        admission(id, true);
        jdbc.queryForList("""
                select p.id from patient_payments p
                where exists (
                    select 1 from patient_bill_items i
                    join patient_charges c on c.id=i.patient_charge_id
                    where i.patient_bill_id=p.patient_bill_id and c.admission_id=?
                )
                order by p.id
                for update of p
                """, id);
        jdbc.queryForList("""
                select b.id from patient_bills b
                where exists (
                    select 1 from patient_bill_items i
                    join patient_charges c on c.id=i.patient_charge_id
                    where i.patient_bill_id=b.id and c.admission_id=?
                )
                for update
                """, id);
        if (dischargeSettlement(id).settled())
            return;
        throw invalid(
                "IPD billing must be reconciled and fully settled; pending, failed, reversed, or unverified payments and outstanding balances prevent discharge");
    }

    private Map<String, Object> withDischargeCutoff(UUID id, Map<String, Object> admission) {
        if (admission.get("discharge_at") != null)
            return admission;
        List<Timestamp> cutoffs = jdbc.query(
                "select effective_discharge_at from discharges where admission_id=? and status='DRAFT' and effective_discharge_at is not null",
                (rs, n) -> rs.getTimestamp(1), id);
        if (cutoffs.isEmpty())
            return admission;
        var scoped = new LinkedHashMap<String, Object>(admission);
        scoped.put("discharge_at", cutoffs.get(0));
        return scoped;
    }
}

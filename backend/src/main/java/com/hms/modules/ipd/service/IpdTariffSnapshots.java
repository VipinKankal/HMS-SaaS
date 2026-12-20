package com.hms.modules.ipd.service;

import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.entity.Bed;
import com.hms.modules.ipd.entity.BedAssignment;
import com.hms.modules.ipd.dto.request.AdmissionRequest;
import com.hms.modules.pricing.service.IpdPricingService;
import com.hms.common.exception.BusinessValidationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

@Service
public class IpdTariffSnapshots {
    private final IpdPricingService pricing;
    private final JdbcTemplate jdbc;
    private final IpdBillingService billing;

    public IpdTariffSnapshots(IpdPricingService pricing, JdbcTemplate jdbc, IpdBillingService billing) {
        this.pricing = pricing;
        this.jdbc = jdbc;
        this.billing = billing;
    }

    @Transactional
    public IpdBillingService.AdmissionBillingResult admission(Admission admission) {
        return admission(admission, null);
    }

    @Transactional
    public IpdBillingService.AdmissionBillingResult admission(Admission admission, AdmissionRequest billingRequest) {
        var settingsRows = jdbc.queryForList(
                "select ipd_partial_grace_minutes from hospital_settings where organization_id=?",
                admission.getOrganizationId());
        Integer graceMinutes = settingsRows.isEmpty()
                ? null
                : (Integer) settingsRows.getFirst().get("ipd_partial_grace_minutes");
        int snapshotGrace = graceMinutes == null ? 120 : graceMinutes;
        admission.setIpdPartialGraceMinutes(snapshotGrace);
        jdbc.update("update admissions set ipd_partial_grace_minutes=? where id=?", snapshotGrace, admission.getId());

        var deposit = pricing.resolve(admission.getOrganizationId(), "IPD_DEPOSIT", admission.getOrganizationId(),
                admission.getBranchId(), admission.getAdmittedAt());
        if (deposit != null)
            jdbc.update(
                    "insert into ipd_admission_deposit_requirements(admission_id,price_version_id,amount,currency_code,scope_branch_id,locked_at) values(?,?,?,?,?,?) on conflict do nothing",
                    admission.getId(), deposit.versionId(), deposit.amount(), deposit.currency(),
                    deposit.scopeBranchId(), Timestamp.from(admission.getAdmittedAt()));
        var price = pricing.resolve(admission.getOrganizationId(), "IPD_ADMISSION", admission.getOrganizationId(),
                admission.getBranchId(), admission.getAdmittedAt());
        if (price == null && billingRequest != null && billingRequest.bedId() != null) {
            price = pricing.accommodation(admission.getOrganizationId(), admission.getBranchId(),
                    billingRequest.bedId(), admission.getAdmittedAt());
        }
        if (price == null) {
            requestFinancialReview(admission.getId(), "IPD_ADMISSION_TARIFF", admission.getOrganizationId(),
                    "No effective published admission tariff existed when emergency care began");
            return IpdBillingService.AdmissionBillingResult.pendingReview();
        }
        jdbc.update(
                """
                        insert into ipd_admission_pricing(admission_id,organization_id,branch_id,tariff_version_id,amount,currency_code,scope_branch_id,locked_at)
                        values(?,?,?,?,?,?,?,?) on conflict(admission_id) do nothing
                        """,
                admission.getId(), admission.getOrganizationId(), admission.getBranchId(), price.versionId(),
                price.amount(), price.currency(), price.scopeBranchId(), Timestamp.from(admission.getAdmittedAt()));
        return billing.postAdmission(admission,
                jdbc.queryForMap("select * from ipd_admission_pricing where admission_id=?", admission.getId()),
                billingRequest);
    }

    @Transactional
    public void occupancy(BedAssignment assignment, Bed bed, Instant at, boolean requirePrice) {
        var price = pricing.accommodation(bed.getOrganizationId(), bed.getBranchId(), bed.getId(), at);
        if (price == null) {
            if (requirePrice) {
                throw new BusinessValidationException(
                        "IPD_BED_TARIFF_REQUIRED", "No effective published tariff exists for the assigned bed");
            }
            requestFinancialReview(assignment.getAdmissionId(), "IPD_BED_TARIFF", bed.getId(),
                    "No effective published bed tariff existed when emergency occupancy began");
            return;
        }
        assignment.setIpdTariffVersionId(price.versionId());
        assignment.setIpdDailyTariff(price.amount());
        assignment.setIpdCurrencyCode(price.currency());
        assignment.setIpdScopeBranchId(price.scopeBranchId());
    }

    public void lockAdmission(UUID admission) {
        jdbc.queryForObject("select pg_advisory_xact_lock(hashtextextended(?,0))", Object.class,
                "ipd-occupancy:" + admission);
    }

    private void requestFinancialReview(UUID admissionId, String reviewType, UUID sourceId, String reason) {
        jdbc.update("""
                insert into ipd_financial_review_requests(id, admission_id, review_type, source_id, reason)
                values(?, ?, ?, ?, ?)
                on conflict(admission_id, review_type, source_id) do nothing
                """, UUID.randomUUID(), admissionId, reviewType, sourceId, reason);
    }
}

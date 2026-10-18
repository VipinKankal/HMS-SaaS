package com.hms.metering.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.audit.service.AuditService;
import com.hms.branch.repository.BranchRepository;
import com.hms.clinical.entity.Consultation;
import com.hms.clinical.repository.ConsultationRepository;
import com.hms.metering.entity.VisitUsage;
import com.hms.metering.repository.VisitUsageRepository;
import com.hms.opd.entity.OpdVisit;
import com.hms.opd.repository.OpdVisitRepository;
import com.hms.subscription.entity.Subscription;
import com.hms.subscription.repository.SubscriptionRepository;
import com.hms.subscription.security.SubscriptionAccessPolicy;

/**
 * Visit-based subscription metering. Counts completed doctor consultations against
 * the correct organization, branch, subscription, and billing period.
 *
 * <p>Metering rules (approved FLOW-03 spec):</p>
 * <ul>
 *   <li>+1 for each independent completed doctor consultation.</li>
 *   <li>+1 for follow-up consultations (including free follow-ups).</li>
 *   <li>+1 for a second independent consultation on the same day.</li>
 *   <li>0 for registration, booking, check-in, cancellations, no-shows
 *       (these never create a Consultation record).</li>
 *   <li>0 for editing an existing consultation (update does not trigger metering).</li>
 *   <li>0 for reopening the same encounter: an amendment correction links to its
 *       original via {@code previousConsultationId} and is not double-counted.</li>
 *   <li>0 for vitals, prescriptions, lab orders, radiology orders within the
 *       same encounter (different entities, no Consultation created).</li>
 *   <li>0 for duplicate processing of the same consultation event (idempotent
 *       metering key + database unique constraints).</li>
 * </ul>
 *
 * <p>Concurrency: the idempotent metering key ({@code consultation:{id}}) is guarded
 * by a unique constraint. A concurrent duplicate triggers a DataIntegrityViolationException
 * which is caught and treated as an idempotent no-op.</p>
 */
@Service
public class VisitMeteringService {

    private static final String AUDIT_MODULE = "METERING";
    private static final String METERING_KEY_PREFIX = "consultation:";
    private static final List<String> ENTITLED_STATUSES = List.of("TRIAL", "ACTIVE");

    private final VisitUsageRepository usageRepository;
    private final ConsultationRepository consultationRepository;
    private final OpdVisitRepository opdVisitRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final BranchRepository branchRepository;
    private final AuditService auditService;

    public VisitMeteringService(VisitUsageRepository usageRepository,
                                ConsultationRepository consultationRepository,
                                OpdVisitRepository opdVisitRepository,
                                SubscriptionRepository subscriptionRepository,
                                BranchRepository branchRepository,
                                AuditService auditService) {
        this.usageRepository = usageRepository;
        this.consultationRepository = consultationRepository;
        this.opdVisitRepository = opdVisitRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.branchRepository = branchRepository;
        this.auditService = auditService;
    }

    /**
     * Idempotently meters a completed consultation. Safe to call multiple times
     * for the same consultation; subsequent calls are no-ops.
     *
     * <p>Amendment corrections (previousConsultationId != null) are not metered
     * because the original completed consultation was already counted.</p>
     *
     * @return true if this call created a new usage record, false if already metered
     *         or not eligible.
     */
    @Transactional
    public boolean meterConsultation(UUID consultationId) {
        if (consultationId == null) {
            return false;
        }

        // Idempotency: check if already metered.
        String meteringKey = METERING_KEY_PREFIX + consultationId;
        if (usageRepository.existsByMeteringKey(meteringKey)) {
            return false;
        }

        Consultation consultation = consultationRepository.findById(consultationId).orElse(null);
        if (consultation == null) {
            return false;
        }

        // Only completed consultations count.
        if (!"COMPLETED".equals(consultation.getStatus())) {
            return false;
        }

        // Amendment corrections do not add an additional visit count.
        if (consultation.getPreviousConsultationId() != null) {
            return false;
        }

        // Resolve the encounter (OPD visit) for branch/organization scoping.
        if (consultation.getOpdVisitId() == null) {
            return false;
        }
        OpdVisit visit = opdVisitRepository.findById(consultation.getOpdVisitId()).orElse(null);
        if (visit == null || visit.getBranchId() == null) {
            return false;
        }

        UUID branchId = visit.getBranchId();
        var branch = branchRepository.findById(branchId).orElse(null);
        if (branch == null || branch.getOrganization() == null) {
            return false;
        }
        UUID organizationId = branch.getOrganization().getId();

        // Resolve the current subscription for this branch (branch-level, falling back to org-level).
        Instant now = Instant.now();
        Optional<Subscription> subscription = subscriptionRepository
                .findFirstByOrganizationIdAndBranchIdAndStatusInOrderByStartAtDesc(
                        organizationId, branchId, ENTITLED_STATUSES);
        if (subscription.isEmpty() || !SubscriptionAccessPolicy.isCurrent(subscription.get(), now)) {
            subscription = subscriptionRepository
                    .findFirstByOrganizationIdAndBranchIdIsNullAndStatusInOrderByStartAtDesc(
                            organizationId, ENTITLED_STATUSES);
        }
        if (subscription.isEmpty() || !SubscriptionAccessPolicy.isCurrent(subscription.get(), now)) {
            // No entitled subscription; do not meter (existing exhaustion policy applies).
            return false;
        }

        // Double-check idempotency with branch-scoped guard (database-level).
        if (usageRepository.existsByEncounterIdAndBranchIdAndReversalOfIsNull(
                consultation.getId(), branchId)) {
            return false;
        }

        Subscription sub = subscription.get();
        VisitUsage usage = new VisitUsage();
        usage.setOrganizationId(organizationId);
        usage.setBranchId(branchId);
        usage.setSubscriptionId(sub.getId());
        usage.setEncounterId(consultation.getId());
        usage.setMeteringKey(meteringKey);
        usage.setBillingPeriodStart(sub.getCurrentPeriodStart());
        usage.setBillingPeriodEnd(sub.getCurrentPeriodEnd());
        usage.setVisitCount(1);
        usage.setMeteredAt(now);
        usage.setCreatedAt(now);

        try {
            usageRepository.saveAndFlush(usage);
        } catch (DataIntegrityViolationException e) {
            // Concurrent duplicate: another transaction already metered this consultation.
            return false;
        }

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "VISIT_METERED", "Consultation", consultationId)
                .withOrganization(organizationId).withSnapshot(null,
                        java.util.Map.of("branchId", branchId,
                                "subscriptionId", sub.getId(),
                                "meteringKey", meteringKey)));

        return true;
    }

    /**
     * Records a legitimate reversal of a visit usage record (e.g. a cancelled
     * consultation that was metered in error). Creates a new reversal row rather
     * than mutating the original, preserving immutable history.
     */
    @Transactional
    public boolean reverseUsage(UUID originalUsageId, String reason) {
        VisitUsage original = usageRepository.findById(originalUsageId).orElse(null);
        if (original == null) {
            return false;
        }
        String reversalKey = "reversal:" + originalUsageId;
        if (usageRepository.existsByMeteringKey(reversalKey)) {
            return false; // Already reversed.
        }

        Instant now = Instant.now();
        VisitUsage reversal = new VisitUsage();
        reversal.setOrganizationId(original.getOrganizationId());
        reversal.setBranchId(original.getBranchId());
        reversal.setSubscriptionId(original.getSubscriptionId());
        reversal.setEncounterId(original.getEncounterId());
        reversal.setMeteringKey(reversalKey);
        reversal.setBillingPeriodStart(original.getBillingPeriodStart());
        reversal.setBillingPeriodEnd(original.getBillingPeriodEnd());
        reversal.setVisitCount(-original.getVisitCount());
        reversal.setReversalOf(original.getId());
        reversal.setMeteredAt(now);
        reversal.setCreatedAt(now);

        try {
            usageRepository.saveAndFlush(reversal);
        } catch (DataIntegrityViolationException e) {
            return false;
        }

        auditService.record(AuditService.AuditEntry.of(
                        AUDIT_MODULE, "VISIT_USAGE_REVERSED", "VisitUsage", originalUsageId)
                .withOrganization(original.getOrganizationId()).withSnapshot(null,
                        java.util.Map.of("reason", reason == null ? "" : reason)));
        return true;
    }

    /**
     * Returns the net consumed visits for a branch within a billing period.
     * Counts positive metering records minus reversals.
     */
    @Transactional(readOnly = true)
    public long consumedVisits(UUID organizationId, UUID branchId, Instant periodStart, Instant periodEnd) {
        long count = usageRepository.countByOrganizationIdAndBranchIdAndMeteredAtBetween(
                organizationId, branchId, periodStart, periodEnd);
        // Subtract reversals (negative visit_count rows).
        var reversals = usageRepository.findByOrganizationIdAndBranchIdAndMeteredAtBetweenOrderByMeteredAtAsc(
                organizationId, branchId, periodStart, periodEnd);
        long net = 0;
        for (VisitUsage u : reversals) {
            net += u.getVisitCount();
        }
        return net;
    }

    /**
     * Returns total consumed visits for an organization within a period.
     */
    @Transactional(readOnly = true)
    public long consumedVisitsForOrganization(UUID organizationId, Instant periodStart, Instant periodEnd) {
        var records = usageRepository.findByOrganizationIdAndBranchIdAndMeteredAtBetweenOrderByMeteredAtAsc(
                organizationId, null, periodStart, periodEnd);
        // This method requires branchId; use aggregate count instead.
        return usageRepository.countByOrganizationIdAndMeteredAtBetween(organizationId, periodStart, periodEnd);
    }
}

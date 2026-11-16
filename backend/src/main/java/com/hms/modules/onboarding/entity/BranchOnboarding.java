package com.hms.modules.onboarding.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Map;
import java.util.UUID;

/**
 * FLOW-03 branch onboarding workflow record. Created atomically when a hospital owner
 * creates a new branch together with a visit-based subscription plan and the prospective
 * hospital administrator's email.
 *
 * <p>The {@code adminEmail} is immutable after creation: checkout, payment, and invitation
 * endpoints must never mutate it. The invitation recipient is always derived from this
 * persisted value. If an email correction is required, a separate explicitly authorized
 * correction workflow must be used.</p>
 *
 * <p>Branch setup advances from {@code PENDING_APPROVAL} to {@code APPROVED}, then
 * {@code INVITED} and {@code ACCEPTED}. The subscription stays pending until the
 * assigned Hospital Admin's first successful login. Rejected or cancelled requests
 * keep the invitation locked.</p>
 */
@Entity
@Table(name = "branch_onboarding")
public class BranchOnboarding {

    public static final String STATUS_PENDING_PAYMENT = "PENDING_PAYMENT";
    public static final String STATUS_PENDING_APPROVAL = "PENDING_APPROVAL";
    public static final String STATUS_SUBMITTED = "SUBMITTED";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_PAYMENT_FAILED = "PAYMENT_FAILED";
    public static final String STATUS_PAID = "PAID";
    public static final String STATUS_ACTIVATED = "ACTIVATED";
    public static final String STATUS_INVITED = "INVITED";
    public static final String STATUS_ACCEPTED = "ACCEPTED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = false, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "plan_id", nullable = false, columnDefinition = "UUID")
    private UUID planId;

    @Column(name = "subscription_id", nullable = true, columnDefinition = "UUID")
    private UUID subscriptionId;

    @Column(name = "invoice_id", nullable = true, columnDefinition = "UUID")
    private UUID invoiceId;

    @Column(name = "payment_id", nullable = true, columnDefinition = "UUID")
    private UUID paymentId;

    /** Immutable after insert. The invitation recipient is always derived from this value. */
    @Column(name = "admin_email", length = 255)
    private String adminEmail;

    @Column(name = "admin_name", length = 200)
    private String adminName;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "branch_name_snapshot", nullable = false, length = 200)
    private String branchNameSnapshot;

    @Column(name = "plan_name_snapshot", length = 100)
    private String planNameSnapshot;

    @Column(name = "amount_due", columnDefinition = "NUMERIC(19,4)")
    private BigDecimal amountDue;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency_code", length = 3)
    private String currencyCode;

    @Column(name = "payment_reference", length = 255)
    private String paymentReference;

    @Column(name = "invitation_id", columnDefinition = "UUID")
    private UUID invitationId;

    @Column(name = "activated_at", columnDefinition = "TIMESTAMPTZ")
    private Instant activatedAt;

    @Column(name = "invited_at", columnDefinition = "TIMESTAMPTZ")
    private Instant invitedAt;

    @Column(name = "cancelled_at", columnDefinition = "TIMESTAMPTZ")
    private Instant cancelledAt;

    @Column(name = "reviewed_by", columnDefinition = "UUID")
    private UUID reviewedBy;

    @Column(name = "reviewed_at", columnDefinition = "TIMESTAMPTZ")
    private Instant reviewedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;
    @Column(name = "rejection_source", length = 30)
    private String rejectionSource;
    @Column(name = "rejected_at", columnDefinition = "TIMESTAMPTZ")
    private Instant rejectedAt;

    @Column(name = "branch_type", length = 50) private String branchType;
    @Column(name = "maps_link", length = 500) private String mapsLink;
    @Column(name = "setup_type", length = 30) private String setupType;
    @Column(name = "expected_doctors") private Integer expectedDoctors;
    @Column(name = "expected_staff") private Integer expectedStaff;
    @Column(name = "bed_capacity") private Integer bedCapacity;
    @Column(name = "monthly_visits_estimate") private Integer monthlyVisitsEstimate;
    @Column(name = "system_users_estimate") private Integer systemUsersEstimate;
    @Column(name = "admits_patients", nullable = false) private boolean admitsPatients;
    @Column(name = "expected_opening_date") private java.time.LocalDate expectedOpeningDate;
    @Column(name = "facilities", columnDefinition = "TEXT") private String facilities;
    @Column(name = "visit_contact_name", length = 200) private String visitContactName;
    @Column(name = "visit_contact_mobile", length = 30) private String visitContactMobile;
    @Column(name = "preferred_visit_date") private java.time.LocalDate preferredVisitDate;
    @Column(name = "setup_notes", length = 2000) private String setupNotes;
    @Column(name = "scheduled_visit_date") private java.time.LocalDate scheduledVisitDate;
    @Column(name = "scheduled_visit_time") private LocalTime scheduledVisitTime;
    @Column(name = "visit_status", nullable = false, length = 30) private String visitStatus;
    @Column(name = "visit_completed_at", columnDefinition = "TIMESTAMPTZ") private Instant visitCompletedAt;
    @Column(name = "visit_report_submitted_at", columnDefinition = "TIMESTAMPTZ") private Instant visitReportSubmittedAt;
    @Column(name = "visit_report_submitted_by", columnDefinition = "UUID") private UUID visitReportSubmittedBy;
    @Column(name = "super_admin_notes", length = 2000) private String superAdminNotes;
    @Column(name = "visit_required", nullable = false) private boolean visitRequired;
    @Column(name = "assigned_verification_person", length = 200) private String assignedVerificationPerson;
    @Column(name = "verified_capacity") private Integer verifiedCapacity;
    @Column(name = "verification_report", columnDefinition = "TEXT") private String verificationReport;
    @Column(name = "recommended_plan_id", columnDefinition = "UUID") private UUID recommendedPlanId;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "site_visit_custom_plan", columnDefinition = "JSONB") private Map<String, Object> siteVisitCustomPlan;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "recommended_plan_snapshot", columnDefinition = "JSONB") private Map<String, Object> recommendedPlanSnapshot;
    @Column(name = "plan_recommendation_status", nullable = false, length = 30) private String planRecommendationStatus = "NONE";
    @Column(name = "plan_recommendation_reason", length = 2000) private String planRecommendationReason;
    @Column(name = "plan_recommendation_inspection_id", columnDefinition = "UUID") private UUID planRecommendationInspectionId;
    @Column(name = "plan_recommendation_by", columnDefinition = "UUID") private UUID planRecommendationBy;
    @Column(name = "plan_recommendation_at", columnDefinition = "TIMESTAMPTZ") private Instant planRecommendationAt;
    @Column(name = "owner_plan_decision", length = 30) private String ownerPlanDecision;
    @Column(name = "owner_plan_decision_reason", length = 2000) private String ownerPlanDecisionReason;
    @Column(name = "owner_plan_decision_by", columnDefinition = "UUID") private UUID ownerPlanDecisionBy;
    @Column(name = "owner_plan_decision_at", columnDefinition = "TIMESTAMPTZ") private Instant ownerPlanDecisionAt;
    @Column(name = "payment_receipt_reference", length = 500) private String paymentReceiptReference;
    @Column(name = "payment_submitted_at", columnDefinition = "TIMESTAMPTZ") private Instant paymentSubmittedAt;
    @Column(name = "payment_verified_at", columnDefinition = "TIMESTAMPTZ") private Instant paymentVerifiedAt;
    @Column(name = "payment_verified_by", columnDefinition = "UUID") private UUID paymentVerifiedBy;
    @Column(name = "payment_verification_notes", length = 2000) private String paymentVerificationNotes;
    @Column(name = "client_interest_status", nullable = false, length = 30) private String clientInterestStatus = "INTERESTED";
    @Column(name = "client_interest_reason", length = 1000) private String clientInterestReason;
    @Column(name = "onboarding_status", nullable = false, length = 30) private String onboardingStatus = "IN_PROGRESS";
    @Column(name = "request_source", nullable = false, length = 40) private String requestSource = "HOSPITAL_OWNER";
    @Column(name = "waiver_reason", length = 2000) private String waiverReason;
    @Column(name = "waiver_authorized_by", columnDefinition = "UUID") private UUID waiverAuthorizedBy;
    @Column(name = "waiver_authorized_at", columnDefinition = "TIMESTAMPTZ") private Instant waiverAuthorizedAt;

    @Column(name = "created_by", columnDefinition = "UUID")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public BranchOnboarding() { }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public UUID getBranchId() { return branchId; }
    public void setBranchId(UUID branchId) { this.branchId = branchId; }

    public UUID getPlanId() { return planId; }
    public void setPlanId(UUID planId) { this.planId = planId; }

    public UUID getSubscriptionId() { return subscriptionId; }
    public void setSubscriptionId(UUID subscriptionId) { this.subscriptionId = subscriptionId; }

    public UUID getInvoiceId() { return invoiceId; }
    public void setInvoiceId(UUID invoiceId) { this.invoiceId = invoiceId; }

    public UUID getPaymentId() { return paymentId; }
    public void setPaymentId(UUID paymentId) { this.paymentId = paymentId; }

    public String getAdminEmail() { return adminEmail; }
    public void setAdminEmail(String adminEmail) { this.adminEmail = adminEmail; }
    public String getAdminName() { return adminName; }
    public void setAdminName(String adminName) { this.adminName = adminName; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getBranchNameSnapshot() { return branchNameSnapshot; }
    public void setBranchNameSnapshot(String branchNameSnapshot) { this.branchNameSnapshot = branchNameSnapshot; }

    public String getPlanNameSnapshot() { return planNameSnapshot; }
    public void setPlanNameSnapshot(String planNameSnapshot) { this.planNameSnapshot = planNameSnapshot; }

    public BigDecimal getAmountDue() { return amountDue; }
    public void setAmountDue(BigDecimal amountDue) { this.amountDue = amountDue; }

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public String getPaymentReference() { return paymentReference; }
    public void setPaymentReference(String paymentReference) { this.paymentReference = paymentReference; }

    public UUID getInvitationId() { return invitationId; }
    public void setInvitationId(UUID invitationId) { this.invitationId = invitationId; }

    public Instant getActivatedAt() { return activatedAt; }
    public void setActivatedAt(Instant activatedAt) { this.activatedAt = activatedAt; }

    public Instant getInvitedAt() { return invitedAt; }
    public void setInvitedAt(Instant invitedAt) { this.invitedAt = invitedAt; }

    public Instant getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(Instant cancelledAt) { this.cancelledAt = cancelledAt; }

    public UUID getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(UUID reviewedBy) { this.reviewedBy = reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
    public String getRejectionSource() { return rejectionSource; }
    public void setRejectionSource(String rejectionSource) { this.rejectionSource = rejectionSource; }
    public Instant getRejectedAt() { return rejectedAt; }
    public void setRejectedAt(Instant rejectedAt) { this.rejectedAt = rejectedAt; }
    public void setBranchType(String value) { branchType = value; }
    public void setMapsLink(String value) { mapsLink = value; }
    public void setSetupType(String value) { setupType = value; }
    public void setExpectedDoctors(Integer value) { expectedDoctors = value; }
    public void setExpectedStaff(Integer value) { expectedStaff = value; }
    public void setBedCapacity(Integer value) { bedCapacity = value; }
    public void setMonthlyVisitsEstimate(Integer value) { monthlyVisitsEstimate = value; }
    public void setSystemUsersEstimate(Integer value) { systemUsersEstimate = value; }
    public void setAdmitsPatients(boolean value) { admitsPatients = value; }
    public void setExpectedOpeningDate(java.time.LocalDate value) { expectedOpeningDate = value; }
    public void setFacilities(String value) { facilities = value; }
    public void setVisitContactName(String value) { visitContactName = value; }
    public void setVisitContactMobile(String value) { visitContactMobile = value; }
    public void setPreferredVisitDate(java.time.LocalDate value) { preferredVisitDate = value; }
    public void setSetupNotes(String value) { setupNotes = value; }
    public String getBranchType() { return branchType; }
    public String getMapsLink() { return mapsLink; }
    public String getSetupType() { return setupType; }
    public Integer getExpectedDoctors() { return expectedDoctors; }
    public Integer getExpectedStaff() { return expectedStaff; }
    public Integer getBedCapacity() { return bedCapacity; }
    public Integer getMonthlyVisitsEstimate() { return monthlyVisitsEstimate; }
    public Integer getSystemUsersEstimate() { return systemUsersEstimate; }
    public boolean isAdmitsPatients() { return admitsPatients; }
    public java.time.LocalDate getExpectedOpeningDate() { return expectedOpeningDate; }
    public String getFacilities() { return facilities; }
    public String getVisitContactName() { return visitContactName; }
    public String getVisitContactMobile() { return visitContactMobile; }
    public java.time.LocalDate getPreferredVisitDate() { return preferredVisitDate; }
    public String getSetupNotes() { return setupNotes; }
    public java.time.LocalDate getScheduledVisitDate() { return scheduledVisitDate; }
    public void setScheduledVisitDate(java.time.LocalDate value) { scheduledVisitDate = value; }
    public LocalTime getScheduledVisitTime() { return scheduledVisitTime; }
    public void setScheduledVisitTime(LocalTime value) { scheduledVisitTime = value; }
    public String getVisitStatus() { return visitStatus; }
    public void setVisitStatus(String value) { visitStatus = value; }
    public Instant getVisitCompletedAt() { return visitCompletedAt; }
    public void setVisitCompletedAt(Instant value) { visitCompletedAt = value; }
    public Instant getVisitReportSubmittedAt() { return visitReportSubmittedAt; }
    public void setVisitReportSubmittedAt(Instant value) { visitReportSubmittedAt = value; }
    public UUID getVisitReportSubmittedBy() { return visitReportSubmittedBy; }
    public void setVisitReportSubmittedBy(UUID value) { visitReportSubmittedBy = value; }
    public String getSuperAdminNotes() { return superAdminNotes; }
    public void setSuperAdminNotes(String value) { superAdminNotes = value; }
    public boolean isVisitRequired() { return visitRequired; }
    public void setVisitRequired(boolean value) { visitRequired = value; }
    public String getAssignedVerificationPerson() { return assignedVerificationPerson; }
    public void setAssignedVerificationPerson(String value) { assignedVerificationPerson = value; }
    public Integer getVerifiedCapacity() { return verifiedCapacity; }
    public void setVerifiedCapacity(Integer value) { verifiedCapacity = value; }
    public String getVerificationReport() { return verificationReport; }
    public void setVerificationReport(String value) { verificationReport = value; }
    public UUID getRecommendedPlanId() { return recommendedPlanId; }
    public void setRecommendedPlanId(UUID value) { recommendedPlanId = value; }
    public Map<String, Object> getSiteVisitCustomPlan() { return siteVisitCustomPlan; }
    public void setSiteVisitCustomPlan(Map<String, Object> value) { siteVisitCustomPlan = value; }
    public Map<String, Object> getRecommendedPlanSnapshot() { return recommendedPlanSnapshot; }
    public void setRecommendedPlanSnapshot(Map<String, Object> value) { recommendedPlanSnapshot = value; }
    public String getPlanRecommendationStatus() { return planRecommendationStatus; }
    public void setPlanRecommendationStatus(String value) { planRecommendationStatus = value; }
    public String getPlanRecommendationReason() { return planRecommendationReason; }
    public void setPlanRecommendationReason(String value) { planRecommendationReason = value; }
    public UUID getPlanRecommendationInspectionId() { return planRecommendationInspectionId; }
    public void setPlanRecommendationInspectionId(UUID value) { planRecommendationInspectionId = value; }
    public UUID getPlanRecommendationBy() { return planRecommendationBy; }
    public void setPlanRecommendationBy(UUID value) { planRecommendationBy = value; }
    public Instant getPlanRecommendationAt() { return planRecommendationAt; }
    public void setPlanRecommendationAt(Instant value) { planRecommendationAt = value; }
    public String getOwnerPlanDecision() { return ownerPlanDecision; }
    public void setOwnerPlanDecision(String value) { ownerPlanDecision = value; }
    public String getOwnerPlanDecisionReason() { return ownerPlanDecisionReason; }
    public void setOwnerPlanDecisionReason(String value) { ownerPlanDecisionReason = value; }
    public UUID getOwnerPlanDecisionBy() { return ownerPlanDecisionBy; }
    public void setOwnerPlanDecisionBy(UUID value) { ownerPlanDecisionBy = value; }
    public Instant getOwnerPlanDecisionAt() { return ownerPlanDecisionAt; }
    public void setOwnerPlanDecisionAt(Instant value) { ownerPlanDecisionAt = value; }
    public String getPaymentReceiptReference() { return paymentReceiptReference; }
    public void setPaymentReceiptReference(String value) { paymentReceiptReference = value; }
    public Instant getPaymentSubmittedAt() { return paymentSubmittedAt; }
    public void setPaymentSubmittedAt(Instant value) { paymentSubmittedAt = value; }
    public Instant getPaymentVerifiedAt() { return paymentVerifiedAt; }
    public void setPaymentVerifiedAt(Instant value) { paymentVerifiedAt = value; }
    public UUID getPaymentVerifiedBy() { return paymentVerifiedBy; }
    public void setPaymentVerifiedBy(UUID value) { paymentVerifiedBy = value; }
    public String getPaymentVerificationNotes() { return paymentVerificationNotes; }
    public void setPaymentVerificationNotes(String value) { paymentVerificationNotes = value; }
    public String getClientInterestStatus() { return clientInterestStatus; }
    public void setClientInterestStatus(String value) { clientInterestStatus = value; }
    public String getClientInterestReason() { return clientInterestReason; }
    public void setClientInterestReason(String value) { clientInterestReason = value; }
    public String getOnboardingStatus() { return onboardingStatus; }
    public void setOnboardingStatus(String value) { onboardingStatus = value; }

    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public String getRequestSource() { return requestSource; }
    public void setRequestSource(String requestSource) { this.requestSource = requestSource; }
    public String getWaiverReason() { return waiverReason; }
    public void setWaiverReason(String waiverReason) { this.waiverReason = waiverReason; }
    public UUID getWaiverAuthorizedBy() { return waiverAuthorizedBy; }
    public void setWaiverAuthorizedBy(UUID waiverAuthorizedBy) { this.waiverAuthorizedBy = waiverAuthorizedBy; }
    public Instant getWaiverAuthorizedAt() { return waiverAuthorizedAt; }
    public void setWaiverAuthorizedAt(Instant waiverAuthorizedAt) { this.waiverAuthorizedAt = waiverAuthorizedAt; }

    /** The Super Admin's final approval unlocks the owner invite; the subscription starts on first Admin login. */
    public boolean isInvitationUnlocked() {
        boolean invitationStateOpen = "IN_PROGRESS".equals(onboardingStatus)
                || (invitationId != null && "COMPLETED".equals(onboardingStatus));
        boolean noVisitSuperAdminSubmission = "SUPER_ADMIN_ONBOARDING".equals(requestSource)
                && !visitRequired && "NOT_REQUIRED".equals(visitStatus);
        return ((noVisitSuperAdminSubmission && (STATUS_SUBMITTED.equals(status)
                || STATUS_INVITED.equals(status) || STATUS_ACCEPTED.equals(status)
                || STATUS_ACTIVATED.equals(status))) || STATUS_APPROVED.equals(status) || STATUS_ACTIVATED.equals(status)
                || STATUS_INVITED.equals(status) || STATUS_ACCEPTED.equals(status))
                && "INTERESTED".equals(clientInterestStatus)
                && invitationStateOpen
                && (noVisitSuperAdminSubmission || reviewedAt != null || paymentVerifiedAt != null || activatedAt != null)
                && (!visitRequired || "COMPLETED".equals(visitStatus));
    }

    public boolean isTerminal() {
        return STATUS_ACCEPTED.equals(status) || STATUS_CANCELLED.equals(status);
    }
}

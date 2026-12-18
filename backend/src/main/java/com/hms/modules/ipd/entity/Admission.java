package com.hms.modules.ipd.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import java.time.Instant;
import java.math.BigDecimal;

@Entity
@Table(name = "admissions")
public class Admission {

    @Column(name = "id", nullable = false, columnDefinition = "UUID")
    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = true, columnDefinition = "UUID")
    private UUID organizationId;

    @Column(name = "branch_id", nullable = true, columnDefinition = "UUID")
    private UUID branchId;

    @Column(name = "patient_id", nullable = true, columnDefinition = "UUID")
    private UUID patientId;

    @Column(name = "admission_type_id", nullable = true, columnDefinition = "UUID")
    private UUID admissionTypeId;

    @Column(name = "admission_type_code", nullable = true, length = 50)
    private String admissionTypeCode;

    @Column(name = "admission_number", nullable = true, columnDefinition = "VARCHAR(100)")
    private String admissionNumber;

    @Column(name = "admitting_doctor_id", nullable = true, columnDefinition = "UUID")
    private UUID admittingDoctorId;

    @Column(name = "attending_doctor_id", nullable = true, columnDefinition = "UUID")
    private UUID attendingDoctorId;

    @Column(name = "referring_doctor_name", nullable = true, length = 150)
    private String referringDoctorName;

    @Column(name = "referring_hospital", nullable = true, length = 200)
    private String referringHospital;

    @Column(name = "department_specialty", nullable = true, length = 150)
    private String departmentSpecialty;

    @Column(name = "referral_notes", nullable = true, columnDefinition = "TEXT")
    private String referralNotes;

    @Column(name = "payment_category", nullable = true, length = 30)
    private String paymentCategory;

    @Column(name = "insurance_company", nullable = true, length = 200)
    private String insuranceCompany;

    @Column(name = "policy_number", nullable = true, length = 100)
    private String policyNumber;

    @Column(name = "tpa_name", nullable = true, length = 150)
    private String tpaName;

    @Column(name = "corporate_company_name", nullable = true, length = 200)
    private String corporateCompanyName;

    @Column(name = "pre_authorization_number", nullable = true, length = 100)
    private String preAuthorizationNumber;

    @Column(name = "estimated_deposit_amount", nullable = true, precision = 15, scale = 2)
    private BigDecimal estimatedDepositAmount;

    @Column(name = "payment_remarks", nullable = true, columnDefinition = "TEXT")
    private String paymentRemarks;

    @Column(name = "attendant_name", nullable = true, length = 150)
    private String attendantName;

    @Column(name = "attendant_relationship", nullable = true, length = 80)
    private String attendantRelationship;

    @Column(name = "attendant_mobile", nullable = true, length = 30)
    private String attendantMobile;

    @Column(name = "admitted_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant admittedAt;

    @Column(name = "admission_source", nullable = true, length = 50)
    private String admissionSource;

    @Column(name = "admission_priority", nullable = true, length = 30)
    private String admissionPriority;

    @Column(name = "discharge_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant dischargeAt;

    @Column(name = "status", nullable = true, columnDefinition = "VARCHAR(30)")
    private String status;

    @Column(name = "reason", nullable = true, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "created_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant createdAt;

    @Column(name = "created_by", nullable = true, columnDefinition = "UUID")
    private UUID createdBy;

    @Column(name = "created_by_name", nullable = true, length = 300)
    private String createdByName;

    @Column(name = "created_by_role", nullable = true, length = 200)
    private String createdByRole;

    @Column(name = "updated_at", nullable = true, columnDefinition = "TIMESTAMPTZ")
    private Instant updatedAt;

    @Column(name = "ipd_partial_grace_minutes", nullable = true)
    private Integer ipdPartialGraceMinutes;

    @PrePersist
    protected void assignId() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }

    public Admission() {
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(UUID organizationId) {
        this.organizationId = organizationId;
    }

    public UUID getBranchId() {
        return branchId;
    }

    public void setBranchId(UUID branchId) {
        this.branchId = branchId;
    }

    public UUID getPatientId() {
        return patientId;
    }

    public void setPatientId(UUID patientId) {
        this.patientId = patientId;
    }

    public UUID getAdmissionTypeId() {
        return admissionTypeId;
    }

    public void setAdmissionTypeId(UUID admissionTypeId) {
        this.admissionTypeId = admissionTypeId;
    }

    public String getAdmissionTypeCode() {
        return admissionTypeCode;
    }

    public void setAdmissionTypeCode(String admissionTypeCode) {
        this.admissionTypeCode = admissionTypeCode;
    }

    public String getAdmissionNumber() {
        return admissionNumber;
    }

    public void setAdmissionNumber(String admissionNumber) {
        this.admissionNumber = admissionNumber;
    }

    public UUID getAdmittingDoctorId() {
        return admittingDoctorId;
    }

    public void setAdmittingDoctorId(UUID admittingDoctorId) {
        this.admittingDoctorId = admittingDoctorId;
    }

    public UUID getAttendingDoctorId() {
        return attendingDoctorId;
    }

    public void setAttendingDoctorId(UUID attendingDoctorId) {
        this.attendingDoctorId = attendingDoctorId;
    }

    public String getReferringDoctorName() {
        return referringDoctorName;
    }

    public void setReferringDoctorName(String referringDoctorName) {
        this.referringDoctorName = referringDoctorName;
    }

    public String getReferringHospital() {
        return referringHospital;
    }

    public void setReferringHospital(String referringHospital) {
        this.referringHospital = referringHospital;
    }

    public String getDepartmentSpecialty() {
        return departmentSpecialty;
    }

    public void setDepartmentSpecialty(String departmentSpecialty) {
        this.departmentSpecialty = departmentSpecialty;
    }

    public String getReferralNotes() {
        return referralNotes;
    }

    public void setReferralNotes(String referralNotes) {
        this.referralNotes = referralNotes;
    }

    public String getPaymentCategory() {
        return paymentCategory;
    }

    public void setPaymentCategory(String paymentCategory) {
        this.paymentCategory = paymentCategory;
    }

    public String getInsuranceCompany() {
        return insuranceCompany;
    }

    public void setInsuranceCompany(String insuranceCompany) {
        this.insuranceCompany = insuranceCompany;
    }

    public String getPolicyNumber() {
        return policyNumber;
    }

    public void setPolicyNumber(String policyNumber) {
        this.policyNumber = policyNumber;
    }

    public String getTpaName() {
        return tpaName;
    }

    public void setTpaName(String tpaName) {
        this.tpaName = tpaName;
    }

    public String getCorporateCompanyName() {
        return corporateCompanyName;
    }

    public void setCorporateCompanyName(String corporateCompanyName) {
        this.corporateCompanyName = corporateCompanyName;
    }

    public String getPreAuthorizationNumber() {
        return preAuthorizationNumber;
    }

    public void setPreAuthorizationNumber(String preAuthorizationNumber) {
        this.preAuthorizationNumber = preAuthorizationNumber;
    }

    public BigDecimal getEstimatedDepositAmount() {
        return estimatedDepositAmount;
    }

    public void setEstimatedDepositAmount(BigDecimal estimatedDepositAmount) {
        this.estimatedDepositAmount = estimatedDepositAmount;
    }

    public String getPaymentRemarks() {
        return paymentRemarks;
    }

    public void setPaymentRemarks(String paymentRemarks) {
        this.paymentRemarks = paymentRemarks;
    }

    public String getAttendantName() {
        return attendantName;
    }

    public void setAttendantName(String attendantName) {
        this.attendantName = attendantName;
    }

    public String getAttendantRelationship() {
        return attendantRelationship;
    }

    public void setAttendantRelationship(String attendantRelationship) {
        this.attendantRelationship = attendantRelationship;
    }

    public String getAttendantMobile() {
        return attendantMobile;
    }

    public void setAttendantMobile(String attendantMobile) {
        this.attendantMobile = attendantMobile;
    }

    public Instant getAdmittedAt() {
        return admittedAt;
    }

    public void setAdmittedAt(Instant admittedAt) {
        this.admittedAt = admittedAt;
    }

    public String getAdmissionSource() {
        return admissionSource;
    }

    public void setAdmissionSource(String admissionSource) {
        this.admissionSource = admissionSource;
    }

    public String getAdmissionPriority() {
        return admissionPriority;
    }

    public void setAdmissionPriority(String admissionPriority) {
        this.admissionPriority = admissionPriority;
    }

    public Instant getDischargeAt() {
        return dischargeAt;
    }

    public void setDischargeAt(Instant dischargeAt) {
        this.dischargeAt = dischargeAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(UUID createdBy) {
        this.createdBy = createdBy;
    }

    public String getCreatedByName() {
        return createdByName;
    }

    public void setCreatedByName(String createdByName) {
        this.createdByName = createdByName;
    }

    public String getCreatedByRole() {
        return createdByRole;
    }

    public void setCreatedByRole(String createdByRole) {
        this.createdByRole = createdByRole;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Integer getIpdPartialGraceMinutes() {
        return ipdPartialGraceMinutes;
    }

    public void setIpdPartialGraceMinutes(Integer ipdPartialGraceMinutes) {
        this.ipdPartialGraceMinutes = ipdPartialGraceMinutes;
    }

}
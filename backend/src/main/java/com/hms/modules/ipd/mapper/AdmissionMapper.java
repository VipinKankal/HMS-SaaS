package com.hms.modules.ipd.mapper;

import java.math.BigDecimal;

import com.hms.modules.ipd.dto.request.AdmissionRequest;
import com.hms.modules.ipd.dto.response.AdmissionResponse;
import com.hms.modules.ipd.entity.Admission;
import com.hms.modules.ipd.enums.AdmissionType;
import com.hms.modules.ipd.enums.LegacyAdmissionTypeCode;
import com.hms.modules.ipd.service.IpdBillingService.AdmissionBillingResult;

public final class AdmissionMapper {

    private AdmissionMapper() { }

    public static AdmissionResponse toResponse(Admission entity) {
        return toResponse(entity, null, null);
    }

    public static AdmissionResponse toResponse(
            Admission entity, com.hms.modules.ipd.entity.AdmissionType legacyType) {
        return toResponse(entity, legacyType, null);
    }

    public static AdmissionResponse toResponse(
            Admission entity,
            com.hms.modules.ipd.entity.AdmissionType legacyType,
            BigDecimal balance) {
        return toResponse(entity, legacyType, balance, null);
    }

    public static AdmissionResponse toResponse(
            Admission entity,
            com.hms.modules.ipd.entity.AdmissionType legacyType,
            BigDecimal balance,
            AdmissionBillingResult billing) {
        String storedCode = entity.getAdmissionTypeCode();
        String masterCode = legacyType == null ? null : legacyType.getCode();
        String code = storedCode == null ? masterCode : storedCode;
        AdmissionType type = AdmissionType.fromCode(code).orElse(null);
        LegacyAdmissionTypeCode legacyCode = LegacyAdmissionTypeCode.fromCode(code).orElse(null);
        String label = legacyType != null && legacyType.getName() != null
                && !legacyType.getName().isBlank()
                ? legacyType.getName()
                : type != null ? type.getDisplayLabel()
                : legacyCode != null ? legacyCode.getDisplayLabel()
                : entity.getAdmissionTypeId() != null || code != null ? "Legacy Admission Type" : null;
        String responseCode = type != null ? type.name() : legacyCode == null ? null : legacyCode.name();
        String responseLegacyCode = masterCode != null
                ? masterCode
                : type == null ? code : null;
        return new AdmissionResponse(
                entity.getId(),
                entity.getOrganizationId(),
                entity.getBranchId(),
                entity.getPatientId(),
                entity.getAdmissionTypeId(),
                entity.getAdmissionNumber(),
                entity.getAdmittingDoctorId(),
                entity.getAdmittedAt(),
                entity.getDischargeAt(),
                entity.getStatus(),
                entity.getReason(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                responseCode,
                label,
                responseLegacyCode,
                entity.getAdmissionSource(),
                entity.getAdmissionPriority(),
                entity.getAttendingDoctorId(),
                entity.getReferringDoctorName(),
                entity.getReferringHospital(),
                entity.getDepartmentSpecialty(),
                entity.getReferralNotes(),
                entity.getPaymentCategory(),
                entity.getInsuranceCompany(),
                entity.getPolicyNumber(),
                entity.getTpaName(),
                entity.getCorporateCompanyName(),
                entity.getPreAuthorizationNumber(),
                entity.getEstimatedDepositAmount(),
                entity.getPaymentRemarks(),
                entity.getAttendantName(),
                entity.getAttendantRelationship(),
                entity.getAttendantMobile(),
                entity.getCreatedBy(),
                entity.getCreatedByName(),
                entity.getCreatedByRole(),
                balance,
                billing == null ? null : billing.billingStatus(),
                billing == null ? null : billing.billId(),
                billing == null ? null : billing.billNumber(),
                billing == null ? null : billing.totalCharges(),
                billing == null ? null : billing.paidAmount(),
                billing == null ? null : billing.outstandingAmount(),
                billing == null ? null : billing.paymentStatus(),
                billing == null ? null : billing.receiptId(),
                billing == null ? null : billing.receiptNumber(),
                billing != null && billing.financialReviewRequired());
    }

    public static void apply(Admission entity, AdmissionRequest request) {
        entity.setAdmissionTypeId(request.admissionTypeId());
        entity.setAdmissionTypeCode(request.admissionTypeCode());
        entity.setAdmittingDoctorId(request.admittingDoctorId());
        entity.setReason(trimmed(request.reason()));
        entity.setAdmissionSource(request.admissionSource() == null || request.admissionSource().isBlank()
                ? "OPD" : request.admissionSource().trim().toUpperCase());
        entity.setAdmissionPriority(request.admissionPriority() == null || request.admissionPriority().isBlank()
                ? "ROUTINE" : request.admissionPriority().trim().toUpperCase());
        entity.setAttendingDoctorId(request.attendingDoctorId());
        entity.setReferringDoctorName(trimmed(request.referringDoctorName()));
        entity.setReferringHospital(trimmed(request.referringHospital()));
        entity.setDepartmentSpecialty(trimmed(request.departmentSpecialty()));
        entity.setReferralNotes(trimmed(request.referralNotes()));
        entity.setPaymentCategory(request.paymentCategory() == null || request.paymentCategory().isBlank()
                ? "SELF_PAY" : request.paymentCategory().trim().toUpperCase());
        entity.setInsuranceCompany(trimmed(request.insuranceCompany()));
        entity.setPolicyNumber(trimmed(request.policyNumber()));
        entity.setTpaName(trimmed(request.tpaName()));
        entity.setCorporateCompanyName(trimmed(request.corporateCompanyName()));
        entity.setPreAuthorizationNumber(trimmed(request.preAuthorizationNumber()));
        entity.setEstimatedDepositAmount(request.estimatedDepositAmount());
        entity.setPaymentRemarks(trimmed(request.paymentRemarks()));
        entity.setAttendantName(trimmed(request.attendantName()));
        entity.setAttendantRelationship(trimmed(request.attendantRelationship()));
        entity.setAttendantMobile(trimmed(request.attendantMobile()));
    }

    private static String trimmed(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

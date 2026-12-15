package com.hms.modules.ipd.dto.response;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.UUID;

public record AdmissionResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID patientId,
        UUID admissionTypeId,
        String admissionNumber,
        UUID admittingDoctorId,
        Instant admittedAt,
        Instant dischargeAt,
        String status,
        String reason,
        Instant createdAt,
        Instant updatedAt,
        String admissionTypeCode,
        String admissionTypeLabel,
        String admissionTypeLegacyCode,
        String admissionSource,
        String admissionPriority,
        UUID attendingDoctorId,
        String referringDoctorName,
        String referringHospital,
        String departmentSpecialty,
        String referralNotes,
        String paymentCategory,
        String insuranceCompany,
        String policyNumber,
        String tpaName,
        String corporateCompanyName,
        String preAuthorizationNumber,
        BigDecimal estimatedDepositAmount,
        String paymentRemarks,
        String attendantName,
        String attendantRelationship,
        String attendantMobile,
        UUID createdBy,
        String createdByName,
        String createdByRole
) {
    public AdmissionResponse(UUID id, UUID organizationId, UUID branchId, UUID patientId,
                             UUID admissionTypeId, String admissionNumber, UUID admittingDoctorId,
                             Instant admittedAt, Instant dischargeAt, String status, String reason,
                             Instant createdAt, Instant updatedAt) {
        this(id, organizationId, branchId, patientId, admissionTypeId, admissionNumber,
                admittingDoctorId, admittedAt, dischargeAt, status, reason, createdAt, updatedAt,
                null, null, null, null, null, null, null, null, null, null,
                null, null, null,
                null, null, null, null, null, null, null, null,
                null, null, null);
    }
}

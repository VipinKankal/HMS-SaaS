package com.hms.modules.ipd.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

import java.util.UUID;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

public record AdmissionRequest(
        @NotNull UUID patientId,
        UUID admissionTypeId,
        String admissionTypeCode,
        UUID admittingDoctorId,
        UUID bedId,
        String reason,
        LocalDate admissionDate,
        LocalTime admissionTime,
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
        @DecimalMin(value = "0.00")
        @Digits(integer = 13, fraction = 2)
        BigDecimal estimatedDepositAmount,
        String paymentRemarks,
        String attendantName,
        String attendantRelationship,
        String attendantMobile,
        String paymentChoice,
        UUID paymentMethodId,
        BigDecimal amountReceived
) {
    public AdmissionRequest(UUID patientId, UUID admissionTypeId, UUID admittingDoctorId,
                            UUID bedId, String reason) {
        this(patientId, admissionTypeId, null, admittingDoctorId, bedId, reason,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null);
    }

    public AdmissionRequest(UUID patientId, UUID admissionTypeId, String admissionTypeCode,
                            UUID admittingDoctorId, UUID bedId, String reason) {
        this(patientId, admissionTypeId, admissionTypeCode, admittingDoctorId, bedId, reason,
                null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null);
    }
}

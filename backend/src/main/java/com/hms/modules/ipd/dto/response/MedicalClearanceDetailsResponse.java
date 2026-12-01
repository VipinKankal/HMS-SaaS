package com.hms.modules.ipd.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MedicalClearanceDetailsResponse(
        UUID admissionId,
        String admissionNumber,
        UUID patientId,
        String patientName,
        String patientUhid,
        UUID branchId,
        String branchName,
        String admissionStatus,
        Instant admittedAt,
        String treatingDoctorName,
        DischargeResponse discharge,
        DischargeClearanceResponse medicalClearance,
        boolean canManageCoveringDoctors,
        List<CoveringDoctorAuthorizationResponse> coveringAuthorizations,
        List<DoctorCandidateResponse> coveringDoctorCandidates,
        List<MedicalClearanceDecisionHistoryResponse> decisionHistory) { }

package com.hms.modules.patient.dto.response;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
public record ReceptionistPatientRegistrationResponse(
        UUID patientId,
        String patientName,
        String uhid,
        Instant registeredAt,
        UUID branchId,
        String familyLinkStatus,
        List<Map<String, Object>> duplicateCandidates,
        boolean duplicateCheckPerformed
) { }

package com.hms.modules.ipd.dto.response;

import java.util.List;

public record DischargeWorkflowResponse(
        DischargeResponse discharge,
        String admissionStatus,
        DischargeClearanceResponse medicalClearance,
        DischargeBillingResponse billingClearance,
        String settlementStatus,
        boolean settlementComplete,
        boolean finalizationEligible,
        List<String> blockers
) { }

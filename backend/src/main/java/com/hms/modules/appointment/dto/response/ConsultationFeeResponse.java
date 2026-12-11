package com.hms.modules.appointment.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

/** The currently applicable consultation fee for the caller's branch. */
public record ConsultationFeeResponse(
        UUID doctorId,
        UUID branchId,
        UUID appointmentTypeId,
        UUID doctorFeeId,
        BigDecimal fee,
        String currencyCode,
        com.hms.modules.appointment.service.FollowUpEligibilityService.Eligibility eligibility
) {
    public ConsultationFeeResponse(UUID doctorId,UUID branchId,UUID appointmentTypeId,UUID doctorFeeId,
            BigDecimal fee,String currencyCode) { this(doctorId,branchId,appointmentTypeId,doctorFeeId,fee,currencyCode,null); }
}

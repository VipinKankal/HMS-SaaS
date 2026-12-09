package com.hms.modules.appointment.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** The currently applicable consultation fee for the caller's branch. */
public record ConsultationFeeResponse(
        UUID doctorId,
        UUID branchId,
        UUID appointmentTypeId,
        UUID doctorFeeId,
        BigDecimal fee,
        String currencyCode,
        com.hms.modules.appointment.service.FollowUpEligibilityService.Eligibility eligibility,
        String consultationType,
        Integer followUpValidityDays,
        LocalDate eligibleUntil,
        boolean readOnly
) {
    public ConsultationFeeResponse(UUID doctorId,UUID branchId,UUID appointmentTypeId,UUID doctorFeeId,
            BigDecimal fee,String currencyCode) {
        this(doctorId,branchId,appointmentTypeId,doctorFeeId,fee,currencyCode,null,"NEW",null,null,true);
    }

    public ConsultationFeeResponse(UUID doctorId,UUID branchId,UUID appointmentTypeId,UUID doctorFeeId,
            BigDecimal fee,String currencyCode,
            com.hms.modules.appointment.service.FollowUpEligibilityService.Eligibility eligibility) {
        this(doctorId,branchId,appointmentTypeId,doctorFeeId,fee,currencyCode,eligibility,
                eligibility == null ? "NEW" : eligibility.feeType(),null,
                eligibility == null ? null : eligibility.eligibilityExpiresOn(),true);
    }

    public UUID getPriceVersionId() { return doctorFeeId; }
    public BigDecimal getAmount() { return fee; }
    public boolean isFollowUpEligible() { return eligibility != null && eligibility.eligible(); }
}

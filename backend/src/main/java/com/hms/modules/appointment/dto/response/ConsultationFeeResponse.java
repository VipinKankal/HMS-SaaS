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
        String currencyCode
) { }

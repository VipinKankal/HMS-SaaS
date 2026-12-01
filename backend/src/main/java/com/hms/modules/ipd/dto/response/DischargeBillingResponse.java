package com.hms.modules.ipd.dto.response;

import java.math.BigDecimal;

public record DischargeBillingResponse(
        String status,
        BigDecimal totalIpdBill,
        BigDecimal totalPaid,
        BigDecimal outstandingAmount,
        String paymentStatus,
        String settlementStatus,
        String reason
) { }

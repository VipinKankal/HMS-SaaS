package com.hms.modules.ipd.dto.response;

import java.math.BigDecimal;

public record DischargeDepartmentBalance(
        String department,
        BigDecimal billedAmount,
        BigDecimal paidAmount,
        BigDecimal outstandingAmount,
        BigDecimal refundAmount
) { }

package com.hms.modules.ipd.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record DischargeInvoiceBalance(
        UUID invoiceId,
        String billNumber,
        String department,
        BigDecimal outstandingAmount
) { }

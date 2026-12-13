package com.hms.modules.appointment.policy;

import java.math.BigDecimal;

public final class AppointmentPaymentStatusPolicy {

    public record Summary(
            String status,
            BigDecimal grossCollected,
            BigDecimal totalRefunded,
            BigDecimal netRetainedAmount) { }

    private AppointmentPaymentStatusPolicy() { }

    public static Summary summarize(
            BigDecimal consultationFee,
            BigDecimal successfulCollectedAmount,
            BigDecimal processedRefundAmount) {
        BigDecimal fee = consultationFee == null ? BigDecimal.ZERO : consultationFee;
        BigDecimal collected = successfulCollectedAmount == null
                ? BigDecimal.ZERO : successfulCollectedAmount;
        BigDecimal refunded = processedRefundAmount == null
                ? BigDecimal.ZERO : processedRefundAmount;
        if (fee.signum() < 0 || collected.signum() < 0 || refunded.signum() < 0) {
            throw new IllegalArgumentException("Consultation payment totals cannot be negative");
        }

        BigDecimal netRetained = collected.subtract(refunded).max(BigDecimal.ZERO);
        if (collected.signum() == 0) {
            return new Summary("UNPAID", collected, refunded, BigDecimal.ZERO);
        }
        if (refunded.compareTo(collected) >= 0) {
            return new Summary("REFUNDED", collected, refunded, netRetained);
        }
        if (refunded.signum() > 0) {
            return new Summary("PARTIALLY_REFUNDED", collected, refunded, netRetained);
        }
        if (netRetained.compareTo(fee) >= 0) {
            return new Summary("PAID", collected, refunded, netRetained);
        }
        if (netRetained.signum() > 0) {
            return new Summary("PARTIALLY_PAID", collected, refunded, netRetained);
        }
        return new Summary("UNPAID", collected, refunded, BigDecimal.ZERO);
    }
}

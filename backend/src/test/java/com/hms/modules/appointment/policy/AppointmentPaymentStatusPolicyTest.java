package com.hms.modules.appointment.policy;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AppointmentPaymentStatusPolicyTest {

    @Test
    void noSuccessfulCollectionRemainsUnpaidEvenWhenRefundAmountIsProvided() {
        var summary = AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500.0000"), BigDecimal.ZERO, BigDecimal.ZERO);

        assertThat(summary.status()).isEqualTo("UNPAID");
        assertThat(summary.netRetainedAmount()).isEqualByComparingTo("0");
    }

    @Test
    void partialAndFullCollectionsUseExactDecimalComparisons() {
        assertThat(AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500.0000"), new BigDecimal("300.0000"), BigDecimal.ZERO).status())
                .isEqualTo("PARTIALLY_PAID");
        assertThat(AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500.0000"), new BigDecimal("500.0000"), BigDecimal.ZERO).status())
                .isEqualTo("PAID");
    }

    @Test
    void processedPartialRefundUsesNetRetainedAmount() {
        var summary = AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500.0000"), new BigDecimal("500.0000"), new BigDecimal("200.0000"));

        assertThat(summary.status()).isEqualTo("PARTIALLY_REFUNDED");
        assertThat(summary.netRetainedAmount()).isEqualByComparingTo("300.0000");
    }

    @Test
    void multipleProcessedPartialRefundsCanFullyRefundTheCollectedAmount() {
        BigDecimal collected = new BigDecimal("500.0000");
        BigDecimal processedRefunds = new BigDecimal("125.0000").add(new BigDecimal("375.0000"));

        var summary = AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500.0000"), collected, processedRefunds);

        assertThat(summary.status()).isEqualTo("REFUNDED");
        assertThat(summary.netRetainedAmount()).isEqualByComparingTo("0");
    }

    @Test
    void requestedOrApprovedRefundsDoNotReduceNetRetainedWhenNotProcessed() {
        var summary = AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500.0000"), new BigDecimal("500.0000"), BigDecimal.ZERO);

        assertThat(summary.status()).isEqualTo("PAID");
        assertThat(summary.netRetainedAmount()).isEqualByComparingTo("500.0000");
    }

    @Test
    void rejectsNegativeTotals() {
        assertThatThrownBy(() -> AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500"), new BigDecimal("-1"), BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

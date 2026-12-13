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
        assertThat(summary.grossCollected()).isEqualByComparingTo("0");
        assertThat(summary.totalRefunded()).isEqualByComparingTo("0");
        assertThat(summary.netRetainedAmount()).isEqualByComparingTo("0");
    }

    @Test
    void partialAndFullCollectionsUseExactDecimalComparisons() {
        var partial = AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500.0000"), new BigDecimal("300.0000"), BigDecimal.ZERO);
        assertThat(partial.status()).isEqualTo("PARTIALLY_PAID");
        assertThat(partial.grossCollected()).isEqualByComparingTo("300.0000");
        assertThat(partial.totalRefunded()).isEqualByComparingTo("0");
        assertThat(partial.netRetainedAmount()).isEqualByComparingTo("300.0000");

        var full = AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500.0000"), new BigDecimal("500.0000"), BigDecimal.ZERO);
        assertThat(full.status()).isEqualTo("PAID");
        assertThat(full.grossCollected()).isEqualByComparingTo("500.0000");
        assertThat(full.netRetainedAmount()).isEqualByComparingTo("500.0000");
    }

    @Test
    void multipleSuccessfulPaymentsAreSummedWithPreciseDecimalValues() {
        BigDecimal successfulPayments = new BigDecimal("125.1250").add(new BigDecimal("374.8750"));

        var summary = AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500.0000"), successfulPayments, BigDecimal.ZERO);

        assertThat(summary.status()).isEqualTo("PAID");
        assertThat(summary.grossCollected()).isEqualByComparingTo("500.0000");
        assertThat(summary.totalRefunded()).isEqualByComparingTo("0.0000");
        assertThat(summary.netRetainedAmount()).isEqualByComparingTo("500.0000");
    }

    @Test
    void processedPartialRefundUsesNetRetainedAmount() {
        var summary = AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500.0000"), new BigDecimal("500.0000"), new BigDecimal("200.0000"));

        assertThat(summary.status()).isEqualTo("PARTIALLY_REFUNDED");
        assertThat(summary.grossCollected()).isEqualByComparingTo("500.0000");
        assertThat(summary.totalRefunded()).isEqualByComparingTo("200.0000");
        assertThat(summary.netRetainedAmount()).isEqualByComparingTo("300.0000");
    }

    @Test
    void multipleProcessedPartialRefundsCanFullyRefundTheCollectedAmount() {
        BigDecimal collected = new BigDecimal("500.0000");
        BigDecimal processedRefunds = new BigDecimal("125.0000").add(new BigDecimal("375.0000"));

        var summary = AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500.0000"), collected, processedRefunds);

        assertThat(summary.status()).isEqualTo("REFUNDED");
        assertThat(summary.grossCollected()).isEqualByComparingTo("500.0000");
        assertThat(summary.totalRefunded()).isEqualByComparingTo("500.0000");
        assertThat(summary.netRetainedAmount()).isEqualByComparingTo("0");
    }

    @Test
    void requestedOrApprovedRefundsDoNotReduceNetRetainedWhenNotProcessed() {
        var summary = AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500.0000"), new BigDecimal("500.0000"), BigDecimal.ZERO);

        assertThat(summary.status()).isEqualTo("PAID");
        assertThat(summary.grossCollected()).isEqualByComparingTo("500.0000");
        assertThat(summary.totalRefunded()).isEqualByComparingTo("0");
        assertThat(summary.netRetainedAmount()).isEqualByComparingTo("500.0000");
    }

    @Test
    void rejectsNegativeTotals() {
        assertThatThrownBy(() -> AppointmentPaymentStatusPolicy.summarize(
                new BigDecimal("500"), new BigDecimal("-1"), BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

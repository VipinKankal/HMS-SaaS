package com.hms.modules.ipd.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class IpdBillingServiceSettlementTest {

    @Test
    void fullyPaidVerifiedBillingIsCleared() {
        var result = IpdBillingService.summarizeSettlement(
                amount("100.00"), amount("100.00"), BigDecimal.ZERO,
                "VERIFIED", true, true, List.of());

        assertThat(result.billingClearanceStatus()).isEqualTo("BILLING_CLEARED");
        assertThat(result.settlementStatus()).isEqualTo("SETTLED");
        assertThat(result.settled()).isTrue();
    }

    @Test
    void outstandingBalanceRemainsPending() {
        var result = IpdBillingService.summarizeSettlement(
                amount("100.00"), amount("60.00"), amount("40.00"),
                "VERIFIED", true, true, List.of());

        assertThat(result.billingClearanceStatus()).isEqualTo("BILLING_PENDING");
        assertThat(result.settlementStatus()).isEqualTo("PENDING");
        assertThat(result.settled()).isFalse();
    }

    @Test
    void failedReversedAndUnverifiedPaymentsCannotClearBilling() {
        for (String paymentStatus : List.of("FAILED", "REVERSED", "UNVERIFIED")) {
            var result = IpdBillingService.summarizeSettlement(
                    amount("100.00"), amount("100.00"), BigDecimal.ZERO,
                    paymentStatus, true, true, List.of());

            assertThat(result.billingClearanceStatus()).isEqualTo("BILLING_NOT_CLEARED");
            assertThat(result.settled()).isFalse();
        }
    }

    @Test
    void pendingPaymentOrRefundCannotClearBilling() {
        var result = IpdBillingService.summarizeSettlement(
                amount("100.00"), amount("100.00"), BigDecimal.ZERO,
                "PENDING", true, true, List.of());

        assertThat(result.billingClearanceStatus()).isEqualTo("BILLING_NOT_CLEARED");
        assertThat(result.settlementStatus()).isEqualTo("NOT_CLEARED");
        assertThat(result.settled()).isFalse();
    }

    @Test
    void paymentStatusRequiresVerifiedPaymentAndRecognizesGatewayFailuresAndRefunds() {
        assertThat(IpdBillingService.paymentStatus(List.of(payment("SUCCESS", false, false, false)), "INR"))
                .isEqualTo("VERIFIED");
        assertThat(IpdBillingService.paymentStatus(List.of(payment("PENDING", true, false, false)), "INR"))
                .isEqualTo("FAILED");
        assertThat(IpdBillingService.paymentStatus(List.of(payment("SUCCESS", false, true, false)), "INR"))
                .isEqualTo("REVERSED");
        assertThat(IpdBillingService.paymentStatus(List.of(payment("SUCCESS", false, false, true)), "INR"))
                .isEqualTo("REFUNDED");
        assertThat(IpdBillingService.paymentStatus(List.of(payment("SUCCESS", false, false, false)), null))
                .isEqualTo("UNVERIFIED");
        assertThat(IpdBillingService.paymentStatus(List.of(payment("PENDING", false, false, false)), "INR"))
                .isEqualTo("PENDING");
    }

    private static Map<String, Object> payment(
            String status, boolean failedTransaction, boolean reversedTransaction, boolean processedRefund) {
        Map<String, Object> record = new HashMap<>();
        record.put("status", status);
        record.put("amount", amount("100.00"));
        record.put("paid_at", Timestamp.from(Instant.now()));
        record.put("currency_code", "INR");
        record.put("has_failed_transaction", failedTransaction);
        record.put("has_reversed_transaction", reversedTransaction);
        record.put("has_unknown_transaction", false);
        record.put("has_pending_refund", false);
        record.put("has_processed_refund", processedRefund);
        record.put("has_unknown_refund", false);
        return record;
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }
}

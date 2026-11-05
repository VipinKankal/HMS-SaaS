package com.hms.roles.superadmin.plans.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class PlanPricingCalculator {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private PlanPricingCalculator() { }

    public static Pricing calculate(BigDecimal price, BigDecimal taxPercent, BigDecimal discountPercent, BigDecimal setupFee) {
        BigDecimal base = amount(price);
        BigDecimal taxRate = amount(taxPercent);
        BigDecimal discountRate = amount(discountPercent);
        BigDecimal setup = amount(setupFee);
        BigDecimal discount = base.multiply(discountRate).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal gst = taxRate.signum() == 0 ? BigDecimal.ZERO.setScale(2)
                : base.multiply(taxRate).divide(HUNDRED.add(taxRate), 2, RoundingMode.HALF_UP);
        BigDecimal total = base.subtract(discount).add(setup).setScale(2, RoundingMode.HALF_UP);
        return new Pricing(base, discount, gst, setup, total);
    }

    private static BigDecimal amount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2) : value.setScale(2, RoundingMode.HALF_UP);
    }

    public record Pricing(BigDecimal basePrice, BigDecimal discountAmount, BigDecimal gstAmount,
                          BigDecimal setupFee, BigDecimal finalPayable) { }
}

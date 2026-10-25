package com.hms.modules.pricing.service;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LaboratoryPricingPolicyTest {
    @Test
    void calculatesAllBulkMethodsUsingDecimalArithmetic() {
        BigDecimal base=new BigDecimal("123.45");
        assertThat(LaboratoryPricing.calculate("EXACT",new BigDecimal("12.34"),null)).isEqualByComparingTo("12.34");
        assertThat(LaboratoryPricing.calculate("FIXED_INCREASE",new BigDecimal("10"),base)).isEqualByComparingTo("133.45");
        assertThat(LaboratoryPricing.calculate("FIXED_DECREASE",new BigDecimal("10"),base)).isEqualByComparingTo("113.45");
        assertThat(LaboratoryPricing.calculate("PERCENT_INCREASE",new BigDecimal("10"),base)).isEqualByComparingTo("135.795");
        assertThat(LaboratoryPricing.calculate("PERCENT_DECREASE",new BigDecimal("10"),base)).isEqualByComparingTo("111.105");
        assertThat(LaboratoryPricing.calculate("PERCENT_INCREASE",new BigDecimal("0.01"),new BigDecimal("0.5"))).isEqualByComparingTo("0.5001");
    }
    @Test
    void rejectsInvalidOrUnpricedAdjustments() {
        assertThatThrownBy(()->LaboratoryPricing.calculate("FIXED_INCREASE",BigDecimal.ONE,null)).hasMessageContaining("exact amount");
        assertThatThrownBy(()->LaboratoryPricing.calculate("FIXED_DECREASE",BigDecimal.TEN,BigDecimal.ONE)).hasMessageContaining("negative");
        assertThatThrownBy(()->LaboratoryPricing.calculate("PERCENT_DECREASE",new BigDecimal("101"),BigDecimal.ZERO)).hasMessageContaining("100");
        assertThatThrownBy(()->LaboratoryPricing.calculate("UNKNOWN",BigDecimal.ONE,BigDecimal.ONE)).hasMessageContaining("Unknown");
        assertThatThrownBy(()->LaboratoryPricing.calculate("EXACT",new BigDecimal("-1"),null)).hasMessageContaining("nonnegative");
    }
    @Test
    void acceptsNonnegativeDecimalAmountsWithinDatabasePrecision() {
        assertThat(LaboratoryPricing.money(new BigDecimal("0.00"))).isTrue();
        assertThat(LaboratoryPricing.money(new BigDecimal("12345.6789"))).isTrue();
        assertThat(LaboratoryPricing.money(new BigDecimal("1.00000"))).isTrue();
        assertThat(LaboratoryPricing.money(new BigDecimal("1.00001"))).isFalse();
        assertThat(LaboratoryPricing.money(new BigDecimal("-0.01"))).isFalse();
        assertThat(LaboratoryPricing.money(null)).isFalse();
        assertThat(LaboratoryPricing.money(new BigDecimal("9999999999999999"))).isFalse();
    }
}

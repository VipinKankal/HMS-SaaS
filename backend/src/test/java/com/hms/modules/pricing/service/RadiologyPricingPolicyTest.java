package com.hms.modules.pricing.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.*;

class RadiologyPricingPolicyTest {
    @ParameterizedTest
    @CsvSource({"EXACT,125,125","INCREASE,125,1125","DECREASE,125,875","PERCENT_INCREASE,12.5,1125","PERCENT_DECREASE,12.5,875"})
    void authoritativeCalculations(String adjustment,String value,String expected) {
        assertThat(RadiologyPricing.calculate(new BigDecimal("1000"),new BigDecimal(value),adjustment)).isEqualByComparingTo(expected);
    }
    @Test void roundsHalfUpAtFourDecimals() {
        assertThat(RadiologyPricing.calculate(new BigDecimal("0.0001"),new BigDecimal("50"),"PERCENT_INCREASE")).isEqualByComparingTo("0.0002");
    }
    @Test void rejectsMissingBaseNegativeResultAndOverflow() {
        assertThatThrownBy(()->RadiologyPricing.calculate(null,BigDecimal.ONE,"INCREASE")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->RadiologyPricing.calculate(BigDecimal.ONE,new BigDecimal("101"),"PERCENT_DECREASE")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->RadiologyPricing.calculate(null,new BigDecimal("1000000000000000"),"EXACT")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->RadiologyPricing.calculate(null,new BigDecimal("1.00001"),"EXACT")).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void protectsSpreadsheetFormulaPrefixes() {
        assertThat(RadiologyPricingImport.cell(" =HYPERLINK(\"bad\")")).startsWith("\"'");
        assertThat(RadiologyPricingImport.cell("@formula")).startsWith("\"'");
        assertThat(RadiologyPricingImport.cell("A, B")).isEqualTo("\"A, B\"");
    }
}

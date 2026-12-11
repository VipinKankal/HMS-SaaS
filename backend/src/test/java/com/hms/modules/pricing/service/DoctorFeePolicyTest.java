package com.hms.modules.pricing.service;

import com.hms.modules.appointment.service.FollowUpEligibilityService;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import static org.assertj.core.api.Assertions.*;

class DoctorFeePolicyTest {
    @Test void calculatesAllRevisionMethodsUsingDecimalRounding() {
        var current=new BigDecimal("500.00"); var value=new BigDecimal("10");
        assertThat(DoctorConsultationPricing.revise(current,"PERCENT_INCREASE",value)).isEqualByComparingTo("550");
        assertThat(DoctorConsultationPricing.revise(current,"PERCENT_DECREASE",value)).isEqualByComparingTo("450");
        assertThat(DoctorConsultationPricing.revise(current,"FIXED_INCREASE",value)).isEqualByComparingTo("510");
        assertThat(DoctorConsultationPricing.revise(current,"FIXED_DECREASE",value)).isEqualByComparingTo("490");
        assertThat(DoctorConsultationPricing.revise(current,"EXACT",value)).isEqualByComparingTo("10");
        assertThatThrownBy(()->DoctorConsultationPricing.revise(current,"UNKNOWN",value)).isInstanceOf(RuntimeException.class);
    }
    @Test void requiresExplicitPositivePairedMoney() {
        assertThat(DoctorConsultationPricing.validMoney(null)).isFalse();
        assertThat(DoctorConsultationPricing.validMoney(BigDecimal.ZERO)).isFalse();
        assertThat(DoctorConsultationPricing.validMoney(new BigDecimal("-1"))).isFalse();
        assertThat(DoctorConsultationPricing.validMoney(new BigDecimal("1.001"))).isFalse();
        assertThat(DoctorConsultationPricing.validMoney(new BigDecimal("1.01"))).isTrue();
    }
    @Test void csvHandlesQuotesCommasAndEmbeddedLinesAndRejectsUnterminatedValues() {
        assertThat(DoctorFeeImport.parse("a,\"b,c\",\"line\ntext\"\r\nx,\"a\"\"b\",z").getFirst())
                .containsExactly("a","b,c","line\ntext");
        assertThat(DoctorFeeImport.cell("=HYPERLINK(\"bad\")")).startsWith("\"'");
        assertThatThrownBy(()->DoctorFeeImport.parse("a,\"b")).isInstanceOf(RuntimeException.class);
    }
    @Test void followUpIncludesAppointmentCalendarDateThroughInclusiveValidityDate() {
        ZoneId zone=ZoneId.of("Asia/Kolkata"); Instant completed=ZonedDateTime.of(2026,10,25,23,30,0,0,zone).toInstant();
        assertThat(FollowUpEligibilityService.withinWindow(completed,completed.plusSeconds(1),zone,7)).isTrue();
        assertThat(FollowUpEligibilityService.withinWindow(completed,ZonedDateTime.of(2026,10,25,1,0,0,0,zone).toInstant(),zone,0)).isTrue();
        assertThat(FollowUpEligibilityService.withinWindow(completed,ZonedDateTime.of(2026,11,1,23,59,59,0,zone).toInstant(),zone,7)).isTrue();
        assertThat(FollowUpEligibilityService.withinWindow(completed,ZonedDateTime.of(2026,11,2,0,0,0,0,zone).toInstant(),zone,7)).isFalse();
        assertThat(FollowUpEligibilityService.withinWindow(completed,ZonedDateTime.of(2026,10,24,23,59,59,0,zone).toInstant(),zone,7)).isFalse();
        assertThat(FollowUpEligibilityService.withinWindow(completed,completed.plusSeconds(86400),zone,0)).isFalse();
    }
    @Test void excelWorkbookRoundTripsTextAmountsAndExplicitOffsetDates() {
        var rows=java.util.List.of(java.util.List.of("Doctor ID","Pricing Scope","Branch","New Consultation Fee","Follow-up Fee","Effective Date","Reason","Base Version ID"),
            java.util.List.of("doctor","CENTRAL","","500","300","2026-11-01T00:00:00+05:30","Annual & reviewed <fees>",""));
        assertThat(DoctorFeeWorkbookReader.read(DoctorFeeWorkbookReader.write(rows))).isEqualTo(rows);
        assertThatThrownBy(()->DoctorFeeWorkbookReader.read(new byte[]{1,2,3})).isInstanceOf(RuntimeException.class);
    }
}

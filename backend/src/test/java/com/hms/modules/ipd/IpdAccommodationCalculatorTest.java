package com.hms.modules.ipd;

import com.hms.modules.ipd.service.IpdAccommodationCalculator;
import com.hms.modules.ipd.service.IpdAccommodationCalculator.*;
import com.hms.common.exception.BusinessValidationException;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

class IpdAccommodationCalculatorTest {
    final Instant start = Instant.parse("2026-10-25T20:43:17.123456Z");

    Segment segment(long from, long to, String rate) {
        return new Segment(UUID.randomUUID(), UUID.randomUUID(), start.plusSeconds(from), start.plusSeconds(to),
                new BigDecimal(rate), "INR");
    }

    Calculation calculate(long seconds, Segment... segments) {
        return IpdAccommodationCalculator.calculate(start, start.plusSeconds(seconds), List.of(segments));
    }

    @Test
    void exact24HoursUsesOneDayAndNeverMidnightBoundaries() {
        var bill = calculate(86400, segment(0, 86400, "2400"));
        assertThat(bill.total()).isEqualByComparingTo("2400");
        assertThat(bill.cycles()).hasSize(1);
    }

    @Test
    void twoHoursExactlyIsEntirelyWaived() {
        var bill = calculate(7200, segment(0, 7200, "2400"));
        assertThat(bill.total()).isZero();
        assertThat(bill.cycles().getFirst().graceWaived()).isTrue();
    }

    @Test
    void oneNanosecondBeyondGraceChargesWeightedFullDay() {
        var end = start.plusSeconds(7200).plusNanos(1);
        var bill = IpdAccommodationCalculator.calculate(start, end,
                List.of(new Segment(UUID.randomUUID(), UUID.randomUUID(), start, end, new BigDecimal("2400"), "INR")));
        assertThat(bill.total()).isEqualByComparingTo("2400");
    }

    @Test
    void fiftyHoursWithSeveralFinalTransfersWaivesAllFinalSegments() {
        var bill = calculate(180000, segment(0, 86400, "2400"), segment(86400, 172800, "4800"),
                segment(172800, 174600, "9600"), segment(174600, 178200, "12000"), segment(178200, 180000, "14400"));
        assertThat(bill.total()).isEqualByComparingTo("7200");
        assertThat(bill.cycles().getLast().allocations()).hasSize(3).allSatisfy(a -> assertThat(a.amount()).isZero());
    }

    @Test
    void completedCyclesUseWeightedHoursWithoutRestartingOnTransfer() {
        var bill = calculate(86400, segment(0, 21600, "2400"), segment(21600, 64800, "4800"),
                segment(64800, 86400, "7200"));
        assertThat(bill.total()).isEqualByComparingTo("4800");
        assertThat(bill.cycles()).hasSize(1);
    }

    @Test
    void finalCycleAboveGraceUsesItsActualDurationAsWeightDenominator() {
        var bill = calculate(183600, segment(0, 172800, "2400"), segment(172800, 176400, "2400"),
                segment(176400, 183600, "4800"));
        assertThat(bill.total()).isEqualByComparingTo("8800");
        assertThat(bill.cycles().getLast().amount()).isEqualByComparingTo("4000");
    }

    @Test
    void finalGraceNeverReducesPreviouslyCompletedCycle() {
        var bill = calculate(90000, segment(0, 86400, "2400"), segment(86400, 90000, "12000"));
        assertThat(bill.total()).isEqualByComparingTo("2400");
    }

    @Test
    void overlapsAndGapsAreRejectedRatherThanDoubleCharged() {
        assertThatThrownBy(() -> calculate(86400, segment(0, 50000, "2400"), segment(49999, 86400, "4800")))
                .isInstanceOf(BusinessValidationException.class);
        assertThatThrownBy(() -> calculate(86400, segment(0, 50000, "2400"), segment(50001, 86400, "4800")))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void missingSnapshotAndMixedCurrenciesCannotBeBilled() {
        assertThatThrownBy(() -> calculate(86400,
                new Segment(UUID.randomUUID(), null, start, start.plusSeconds(86400), BigDecimal.ONE, "INR")))
                .isInstanceOf(BusinessValidationException.class);
        assertThatThrownBy(
                () -> calculate(86400, segment(0, 43200, "2400"),
                        new Segment(UUID.randomUUID(), UUID.randomUUID(), start.plusSeconds(43200),
                                start.plusSeconds(86400), BigDecimal.ONE, "USD")))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void allocationsReconcileExactlyUnderRepeatingDecimalWeights() {
        var bill = calculate(86400, segment(0, 1, "1000"), segment(1, 10000, "2000"),
                segment(10000, 86400, "3333.3333"));
        BigDecimal allocated = BigDecimal.ZERO;
        for (Allocation allocation : bill.cycles().getFirst().allocations()) {
            allocated = allocated.add(allocation.amount());
        }
        assertThat(allocated).isEqualByComparingTo(bill.total());
    }
}

package com.hms.modules.ipd.service;

import com.hms.common.exception.BusinessValidationException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Approved admission-wide rolling cycles. Never performs a database or invoice
 * mutation.
 */
public final class IpdAccommodationCalculator {
    private IpdAccommodationCalculator() {
    }

    public record Segment(UUID assignmentId, UUID versionId, Instant start, Instant end, BigDecimal dailyTariff,
            String currency) {
    }

    public record Allocation(UUID assignmentId, UUID versionId, Instant start, Instant end, BigDecimal seconds,
            BigDecimal dailyTariff, BigDecimal amount) {
    }

    public record Cycle(int number, Instant start, Instant end, boolean graceWaived, BigDecimal amount,
            List<Allocation> allocations) {
    }

    public record Calculation(String policy, String currency, BigDecimal total, List<Cycle> cycles) {
    }

    private static BusinessValidationException invalid(String message) {
        return new BusinessValidationException("IPD_OCCUPANCY_DISCREPANCY", message);
    }

    private static BigDecimal seconds(Instant start, Instant end) {
        Duration d = Duration.between(start, end);
        return BigDecimal.valueOf(d.getSeconds()).add(BigDecimal.valueOf(d.getNano(), 9));
    }

    public static Calculation calculate(Instant admissionAt, Instant dischargeAt, List<Segment> input) {
        return calculate(admissionAt, dischargeAt, input, Duration.ofHours(2));
    }

    public static Calculation calculate(Instant admissionAt, Instant dischargeAt, List<Segment> input,
            Duration gracePeriod) {
        if (admissionAt == null || dischargeAt == null || !dischargeAt.isAfter(admissionAt))
            throw invalid("Admission and final discharge times must form a positive interval");
        if (Duration.between(admissionAt, dischargeAt).toDays() > 36525)
            throw invalid("Admission duration exceeds supported range");
        if (input == null || input.isEmpty())
            throw invalid("No occupancy timeline is available");
        Comparator<Instant> startOrder = Comparator.nullsFirst(Comparator.<Instant>naturalOrder());
        var segments = input.stream().sorted((left, right) -> startOrder.compare(left.start(), right.start())).toList();
        Instant cursor = admissionAt;
        String currency = null;
        for (var s : segments) {
            if (s.start() == null || s.end() == null || !s.end().isAfter(s.start()) || !s.start().equals(cursor))
                throw invalid("Occupancy timeline has a gap, overlap or invalid timestamp");
            if (s.versionId() == null || s.dailyTariff() == null || s.dailyTariff().signum() < 0
                    || s.currency() == null)
                throw invalid("Occupancy has no immutable tariff snapshot; historical rates cannot be inferred");
            if (currency != null && !currency.equals(s.currency()))
                throw invalid("Occupancy contains mixed currencies");
            currency = s.currency();
            cursor = s.end();
        }
        if (!cursor.equals(dischargeAt))
            throw invalid("Occupancy does not end at the authoritative discharge time");
        List<Cycle> cycles = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO.setScale(4);
        Instant from = admissionAt;
        int number = 0;
        while (from.isBefore(dischargeAt)) {
            Instant fullEnd = from.plusSeconds(86400), to = fullEnd.isAfter(dischargeAt) ? dischargeAt : fullEnd;
            BigDecimal duration = seconds(from, to);
            Duration applicableGrace = gracePeriod == null || gracePeriod.isNegative()
                    ? Duration.ZERO
                    : gracePeriod;
            boolean waived = to.isBefore(fullEnd)
                    && duration.compareTo(BigDecimal.valueOf(applicableGrace.toSeconds())) <= 0;
            List<Allocation> allocations = new ArrayList<>();
            BigDecimal preciseTotal = BigDecimal.ZERO, allocated = BigDecimal.ZERO;
            for (var s : segments) {
                Instant start = s.start().isAfter(from) ? s.start() : from, end = s.end().isBefore(to) ? s.end() : to;
                if (!end.isAfter(start))
                    continue;
                BigDecimal elapsed = seconds(start, end);
                BigDecimal raw = waived ? BigDecimal.ZERO
                        : s.dailyTariff().multiply(elapsed).divide(duration, 20, RoundingMode.HALF_UP);
                BigDecimal amount = raw.setScale(4, RoundingMode.DOWN);
                preciseTotal = preciseTotal.add(raw);
                allocated = allocated.add(amount);
                allocations.add(
                        new Allocation(s.assignmentId(), s.versionId(), start, end, elapsed, s.dailyTariff(), amount));
            }
            BigDecimal charge = preciseTotal.setScale(4, RoundingMode.HALF_UP);
            // Assign sub-cent residual deterministically to the last segment; line totals
            // equal cycle totals exactly.
            int last = allocations.size() - 1;
            var a = allocations.get(last);
            allocations.set(last, new Allocation(a.assignmentId(), a.versionId(), a.start(), a.end(), a.seconds(),
                    a.dailyTariff(), a.amount().add(charge.subtract(allocated))));
            cycles.add(new Cycle(++number, from, to, waived, charge, List.copyOf(allocations)));
            total = total.add(charge);
            from = to;
        }
        return new Calculation("ADMISSION_ROLLING_24H_CONFIGURABLE_GRACE_V1", currency, total, List.copyOf(cycles));
    }
}

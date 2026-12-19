package com.hms.modules.ipd.service;

import com.hms.common.exception.BusinessValidationException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Admission-wide rolling 24-hour cycles with hourly tariff allocation. Never
 * performs a database or invoice mutation.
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

    public static Calculation calculate(Instant occupancyStart, Instant dischargeAt, List<Segment> input) {
        return calculate(occupancyStart, dischargeAt, input, Duration.ofHours(2));
    }

    public static Calculation calculate(Instant occupancyStart, Instant dischargeAt, List<Segment> input,
            Duration gracePeriod) {
        return calculate(occupancyStart, dischargeAt, input, gracePeriod, false);
    }

    public static Calculation calculateLegacy(Instant admissionAt, Instant dischargeAt, List<Segment> input,
            Duration gracePeriod) {
        return calculate(admissionAt, dischargeAt, input, gracePeriod, true);
    }

    /**
     * @param occupancyStart
     * @param dischargeAt
     * @param input
     * @param gracePeriod
     * @param legacyPolicy
     * @return
     */
    private static Calculation calculate(Instant occupancyStart, Instant dischargeAt, List<Segment> input,
            Duration gracePeriod, boolean legacyPolicy) {
        if (occupancyStart == null || dischargeAt == null || !dischargeAt.isAfter(occupancyStart))
            throw invalid("Occupancy start and final discharge times must form a positive interval");
        if (Duration.between(occupancyStart, dischargeAt).toDays() > 36525)
            throw invalid("Occupancy duration exceeds supported range");
        if (input == null || input.isEmpty())
            throw invalid("No occupancy timeline is available");
        Comparator<Instant> startOrder = Comparator.nullsFirst(Comparator.<Instant>naturalOrder());
        var segments = input.stream().sorted((left, right) -> startOrder.compare(left.start(), right.start())).toList();
        Instant cursor = occupancyStart;
        String currency = null;
        for (var s : segments) {
            if (s.start() == null || s.end() == null || !s.end().isAfter(s.start()) || !s.start().equals(cursor))
                throw invalid("Occupancy timeline has a gap, overlap or invalid timestamp");
            if (s.assignmentId() == null || s.versionId() == null || s.dailyTariff() == null
                    || s.dailyTariff().signum() < 0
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
        Duration applicableGrace = gracePeriod == null || gracePeriod.isNegative()
                ? Duration.ZERO
                : gracePeriod;
        Segment finalSegment = segments.getLast();
        Instant finalAssignmentStart = finalSegment.start();
        for (int i = segments.size() - 2; i >= 0; i--) {
            Segment previous = segments.get(i);
            if (previous.assignmentId().equals(finalSegment.assignmentId())
                    && previous.end().equals(finalAssignmentStart)) {
                finalAssignmentStart = previous.start();
            }
        }
        boolean waiveFinalSegment = !legacyPolicy
                && Duration.between(finalAssignmentStart, finalSegment.end()).compareTo(applicableGrace) <= 0;
        Instant from = occupancyStart;
        int number = 0;
        while (from.isBefore(dischargeAt)) {
            Instant fullEnd = from.plusSeconds(86400), to = fullEnd.isAfter(dischargeAt) ? dischargeAt : fullEnd;
            BigDecimal cycleSeconds = seconds(from, to);
            Duration cycleDuration = Duration.between(from, to);
            boolean waived = legacyPolicy && to.isBefore(fullEnd)
                    && cycleDuration.compareTo(applicableGrace) <= 0;
            BigDecimal preciseTotal = BigDecimal.ZERO, allocated = BigDecimal.ZERO;
            List<Allocation> allocations = new ArrayList<>();
            int lastChargeable = -1;
            for (var s : segments) {
                Instant start = s.start().isAfter(from) ? s.start() : from, end = s.end().isBefore(to) ? s.end() : to;
                if (!end.isAfter(start))
                    continue;
                BigDecimal elapsed = seconds(start, end);
                boolean waivedSegment = legacyPolicy ? waived
                        : waiveFinalSegment && s.assignmentId().equals(finalSegment.assignmentId())
                                && !s.end().isBefore(finalAssignmentStart);
                BigDecimal denominator = legacyPolicy ? cycleSeconds : BigDecimal.valueOf(86400);
                BigDecimal raw = waivedSegment ? BigDecimal.ZERO
                        : s.dailyTariff().multiply(elapsed)
                                .divide(denominator, 20, RoundingMode.HALF_UP);
                BigDecimal amount = raw.setScale(4, RoundingMode.DOWN);
                preciseTotal = preciseTotal.add(raw);
                allocated = allocated.add(amount);
                if (!waivedSegment) {
                    lastChargeable = allocations.size();
                } else {
                    waived = true;
                }
                allocations.add(
                        new Allocation(s.assignmentId(), s.versionId(), start, end, elapsed, s.dailyTariff(), amount));
            }
            BigDecimal charge = preciseTotal.setScale(4, RoundingMode.HALF_UP);
            if (lastChargeable >= 0) {
                var a = allocations.get(lastChargeable);
                allocations.set(lastChargeable, new Allocation(a.assignmentId(), a.versionId(), a.start(), a.end(),
                        a.seconds(), a.dailyTariff(), a.amount().add(charge.subtract(allocated))));
            }
            cycles.add(new Cycle(++number, from, to, waived, charge, List.copyOf(allocations)));
            total = total.add(charge);
            from = to;
        }
        return new Calculation(legacyPolicy ? "ADMISSION_ROLLING_24H_CONFIGURABLE_GRACE_V1"
                : "ADMISSION_ROLLING_24H_HOURLY_PRORATA_ASIA_KOLKATA_FINAL_ASSIGNMENT_GRACE_V2",
                currency, total, List.copyOf(cycles));
    }
}

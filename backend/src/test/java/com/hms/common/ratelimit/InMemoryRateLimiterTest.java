package com.hms.common.ratelimit;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryRateLimiterTest {

    private final MutableClock clock = new MutableClock(1_700_000_000_000L);
    private final InMemoryRateLimiter limiter = new InMemoryRateLimiter(clock);

    @Test
    void allowsRequestsUpToLimit() {
        for (int i = 0; i < 5; i++) {
            assertTrue(limiter.tryAcquire("client-1|auth", 5, 60).allowed());
        }
    }

    @Test
    void rejectsBeyondLimitWithRetryAfterWithinWindow() {
        for (int i = 0; i < 5; i++) {
            limiter.tryAcquire("client-1|auth", 5, 60);
        }
        RateLimitResult result = limiter.tryAcquire("client-1|auth", 5, 60);
        assertFalse(result.allowed());
        assertTrue(result.retryAfterSeconds() > 0);
        assertTrue(result.retryAfterSeconds() <= 60);
    }

    @Test
    void windowRolloverResetsCount() {
        for (int i = 0; i < 5; i++) {
            limiter.tryAcquire("client-1|auth", 5, 60);
        }
        assertFalse(limiter.tryAcquire("client-1|auth", 5, 60).allowed());

        clock.advanceSeconds(60);

        assertTrue(limiter.tryAcquire("client-1|auth", 5, 60).allowed());
    }

    @Test
    void keysAreIsolated() {
        for (int i = 0; i < 10; i++) {
            limiter.tryAcquire("client-a|auth", 5, 60);
        }
        assertTrue(limiter.tryAcquire("client-b|auth", 5, 60).allowed());
    }

    @Test
    void nonPositiveLimitAndWindowAreNormalized() {
        assertTrue(limiter.tryAcquire("client-1|auth", 0, 0).allowed());
        RateLimitResult result = limiter.tryAcquire("client-1|auth", 0, 0);
        assertFalse(result.allowed());
        assertTrue(result.retryAfterSeconds() > 0);
    }

    private static final class MutableClock extends Clock {

        private volatile Instant instant;

        private MutableClock(long epochMillis) {
            this.instant = Instant.ofEpochMilli(epochMillis);
        }

        private void advanceSeconds(long seconds) {
            this.instant = instant.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
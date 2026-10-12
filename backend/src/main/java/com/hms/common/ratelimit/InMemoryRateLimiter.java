package com.hms.common.ratelimit;

import java.time.Clock;
import java.util.Iterator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe fixed-window in-memory {@link RateLimiter}.
 *
 * <p>Bookkeeping lives in a single JVM heap bucket per {@code key}; a deployment with
 * multiple instances or a need for durable counters should back {@link RateLimiter}
 * with Redis (§57) while PostgreSQL remains the source of truth. The bean is registered
 * by {@link com.hms.common.redis.RedisConfiguration} when Redis is disabled.</p>
 */
public class InMemoryRateLimiter implements RateLimiter {

    private static final long CLEANUP_INTERVAL_MILLIS = 60_000L;

    private final ConcurrentHashMap<String, FixedWindow> windows = new ConcurrentHashMap<>();
    private final Clock clock;
    private final AtomicLong lastCleanupAtMillis = new AtomicLong(Long.MIN_VALUE);

    public InMemoryRateLimiter() {
        this(Clock.systemUTC());
    }

    public InMemoryRateLimiter(Clock clock) {
        this.clock = clock;
    }

    @Override
    public RateLimitResult tryAcquire(String key, int limit, int windowSeconds) {
        long nowMillis = clock.millis();
        int window = Math.max(1, windowSeconds);
        int maxRequests = Math.max(1, limit);
        long windowStart = nowMillis / (window * 1000L);

        FixedWindow[] chosen = new FixedWindow[1];
        windows.compute(key, (k, existing) -> {
            FixedWindow current = existing != null && existing.windowStart == windowStart
                    ? existing
                    : new FixedWindow(windowStart);
            current.count.incrementAndGet();
            chosen[0] = current;
            return current;
        });

        FixedWindow current = chosen[0];
        if (current.count.get() > maxRequests) {
            long remainingMillis = (current.windowStart + 1) * window * 1000L - nowMillis;
            int retryAfter = Math.max(1, (int) Math.ceil(remainingMillis / 1000.0));
            return new RateLimitResult(false, retryAfter);
        }
        maybeCleanup(nowMillis, window);
        return RateLimitResult.allow();
    }

    private void maybeCleanup(long nowMillis, int windowSeconds) {
        long last = lastCleanupAtMillis.get();
        if (nowMillis - last < CLEANUP_INTERVAL_MILLIS
                || !lastCleanupAtMillis.compareAndSet(last, nowMillis)) {
            return;
        }
        long cutoff = nowMillis - 2L * windowSeconds * 1000L;
        Iterator<FixedWindow> it = windows.values().iterator();
        while (it.hasNext()) {
            if (it.next().windowStart * 1000L < cutoff) {
                it.remove();
            }
        }
    }

    private static final class FixedWindow {

        private final long windowStart;
        private final AtomicInteger count = new AtomicInteger();

        private FixedWindow(long windowStart) {
            this.windowStart = windowStart;
        }
    }
}
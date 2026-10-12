package com.hms.common.ratelimit;

/**
 * Server-side request rate limiting (§62). Implementations must be thread-safe
 * and fail open only when disabled; a determinstic, monotonic key as produced
 * by the caller (client + route) is expected.
 */
public interface RateLimiter {

    /**
     * Attempts to record one request for {@code key} within a fixed window of
     * {@code windowSeconds}. Rejects once the in-window count exceeds {@code limit}.
     */
    RateLimitResult tryAcquire(String key, int limit, int windowSeconds);
}
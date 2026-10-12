package com.hms.common.redis;

import com.hms.common.ratelimit.RateLimitResult;
import com.hms.common.ratelimit.RateLimiter;

/**
 * Redis-backed fixed-window {@link RateLimiter}.
 *
 * <p>One counter per key is incremented atomically; the first increment in a window sets
 * the key TTL. Once the in-window count exceeds the limit the request is rejected with a
 * {@code Retry-After} derived from the counter TTL. Redis failures propagate as
 * {@link RedisConnectionException} and fail closed so a broken Redis cannot disable
 * protection. PostgreSQL remains the system of record.</p>
 */
public final class RedisRateLimiter implements RateLimiter {

    private final HmsRedisClient client;
    private final String keyPrefix;

    public RedisRateLimiter(HmsRedisClient client, String keyPrefix) {
        this.client = client;
        this.keyPrefix = keyPrefix == null ? "" : keyPrefix;
    }

    @Override
    public RateLimitResult tryAcquire(String key, int limit, int windowSeconds) {
        int window = Math.max(1, windowSeconds);
        int maxRequests = Math.max(1, limit);
        String redisKey = keyPrefix + key;
        long retryAfter = client.acquireWindow(redisKey, maxRequests, window);
        if (retryAfter == 0) {
            return RateLimitResult.allow();
        }
        return new RateLimitResult(false, (int) Math.min(Integer.MAX_VALUE, Math.max(1, retryAfter)));
    }
}

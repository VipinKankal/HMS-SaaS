package com.hms.common.ratelimit;

/** Result of a rate-limit check for a single request window (§62). */
public record RateLimitResult(boolean allowed, int retryAfterSeconds) {

    public static RateLimitResult allow() {
        return new RateLimitResult(true, 0);
    }
}
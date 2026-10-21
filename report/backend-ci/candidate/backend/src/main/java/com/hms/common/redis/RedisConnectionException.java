package com.hms.common.redis;

/**
 * Raised when a Redis endpoint cannot be reached or answers with an error.
 * Redis-backed rate limiting fails closed: a broken Redis must not silently
 * disable protection on sensitive endpoints.
 */
public class RedisConnectionException extends RuntimeException {

    public RedisConnectionException(String message) {
        super(message);
    }

    public RedisConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
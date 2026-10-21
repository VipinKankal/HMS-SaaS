package com.hms.common.redis;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Redis endpoints for temporary/cache/rate-limit state (§57).
 *
 * <p>PostgreSQL remains the system of record; Redis is only used for short-lived state.
 * Offline builds have no Redis client dependency, so {@link #isEnabled()} defaults to
 * false and the in-memory rate limiter is used. When true, a dependency-free RESP client
 * backs the {@code RateLimiter} abstraction (see {@link RedisConfiguration}).</p>
 */
@Component
@ConfigurationProperties(prefix = "hms.redis")
public class RedisProperties {

    private boolean enabled;

    private String host = "localhost";

    private int port = 6379;

    private String password = "";

    private int timeoutMillis = 2000;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int getTimeoutMillis() {
        return timeoutMillis;
    }

    public void setTimeoutMillis(int timeoutMillis) {
        this.timeoutMillis = timeoutMillis;
    }
}
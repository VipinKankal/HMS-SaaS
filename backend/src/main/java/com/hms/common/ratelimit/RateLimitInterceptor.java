package com.hms.common.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

import com.hms.common.response.ApiErrorResponseWriter;
/**
 * Applies server-side rate limits to sensitive endpoints (§62). Only request URIs
 * matching a configured route are counted; non-matching traffic (and disabled mode)
 * pass through untouched. Rejections return a 429 envelope with the standard error
 * code and a {@code Retry-After} header.
 */
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    public static final String ERROR_CODE = "RATE_LIMIT_EXCEEDED";

    private static final String RETRY_AFTER_HEADER = "Retry-After";

    private final RateLimitProperties properties;
    private final RateLimiter rateLimiter;
    private final ApiErrorResponseWriter errorWriter;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public RateLimitInterceptor(RateLimitProperties properties, RateLimiter rateLimiter,
                                ApiErrorResponseWriter errorWriter) {
        this.properties = properties;
        this.rateLimiter = rateLimiter;
        this.errorWriter = errorWriter;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (request.getRequestURI().startsWith("/api/v1/auth/mfa/")
                || "/api/v1/auth/change-password".equals(request.getRequestURI())) {
            return true;
        }
        if (!properties.isEnabled() || !(handler instanceof HandlerMethod)) {
            return true;
        }
        RateLimitProperties.Route route = matchRoute(request.getRequestURI());
        if (route == null) {
            return true;
        }
        int windowSeconds = Math.max(1, route.windowSecondsOr(properties.getDefaultWindowSeconds()));
        RateLimitResult result = rateLimiter.tryAcquire(clientIp(request) + "|" + route.getPattern(),
                route.limitOr(properties.getDefaultLimit()), windowSeconds);
        if (result.allowed()) {
            return true;
        }
        int retryAfterSeconds = Math.max(1, Math.min(windowSeconds, result.retryAfterSeconds()));
        response.setHeader(RETRY_AFTER_HEADER, String.valueOf(retryAfterSeconds));
        errorWriter.write(request, response, HttpStatus.TOO_MANY_REQUESTS, ERROR_CODE,
                "Too many requests from this client; retry after " + retryAfterSeconds + " seconds.");
        return false;
    }

    private RateLimitProperties.Route matchRoute(String uri) {
        for (RateLimitProperties.Route route : properties.effectiveRoutes()) {
            if (pathMatcher.match(route.getPattern(), uri)) {
                return route;
            }
        }
        return null;
    }

    private String clientIp(HttpServletRequest request) {
        // Forwarding headers are attacker-controlled unless a trusted deployment
        // proxy/container has validated them and rewritten the remote address.
        return request.getRemoteAddr();
    }
}

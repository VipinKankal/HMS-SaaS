package com.hms.common.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Rate-limit configuration for sensitive endpoints (§62).
 *
 * <p>Routes can be overridden via {@code hms.rate-limit.routes}. When no routes are
 * configured, the built-in sensible defaults below apply. A route without an explicit
 * limit or window falls back to {@link #getDefaultLimit()}/{@link #getDefaultWindowSeconds()}.</p>
 */
@Component
@ConfigurationProperties(prefix = "hms.rate-limit")
public class RateLimitProperties {

    private boolean enabled = true;

    private int defaultLimit = 100;

    private int defaultWindowSeconds = 60;

    private int accountLoginLimit = 20;

    private int accountLoginWindowSeconds = 60;

    private List<Route> routes = new ArrayList<>();

    /** Built-in defaults for authentication, reset, portal, payments, webhooks and reports. */
    public static final List<Route> DEFAULT_ROUTES = List.of(
            route("/api/v1/staff/invitations/**", 20, 60),
            route("/api/v1/staff/onboarding", 20, 60),
            route("/api/v1/auth/forgot-password", 5, 300),
            route("/api/v1/auth/verify-reset-otp", 10, 300),
            route("/api/v1/auth/reset-password", 5, 300),
            route("/api/v1/auth/hospital/session-recovery/**", 30, 60),
            route("/api/v1/auth/hospital/session-recovery-v2/**", 30, 60),
            route("/api/v1/auth/tenant-context", 30, 60),
            route("/api/v1/auth/**", 20, 60),
            route("/api/v1/users/*/reset-password", 5, 900),
            route("/api/v1/portal/auth/**", 20, 60),
            route("/api/v1/portal/**", 60, 60),
            route("/api/v1/reports/**", 20, 60),
            route("/api/v1/webhooks/**", 300, 60),
            route("/api/v1/patient-bills/**", 120, 60),
            route("/api/v1/patient-payments/**", 120, 60),
            route("/api/v1/patient-refunds/**", 120, 60),
            route("/api/v1/saas-payments/**", 120, 60),
            route("/api/v1/saas-invoices/**", 120, 60),
            route("/api/v1/lab-reports/**", 60, 60),
            route("/api/v1/radiology/reports/**", 60, 60));

    public List<Route> effectiveRoutes() {
        return routes.isEmpty() ? DEFAULT_ROUTES : routes;
    }

    public boolean isEnabled() { return enabled; }

    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public int getDefaultLimit() { return defaultLimit; }

    public void setDefaultLimit(int defaultLimit) { this.defaultLimit = defaultLimit; }

    public int getDefaultWindowSeconds() { return defaultWindowSeconds; }

    public void setDefaultWindowSeconds(int defaultWindowSeconds) { this.defaultWindowSeconds = defaultWindowSeconds; }

    public int getAccountLoginLimit() { return accountLoginLimit; }

    public void setAccountLoginLimit(int accountLoginLimit) { this.accountLoginLimit = accountLoginLimit; }

    public int getAccountLoginWindowSeconds() { return accountLoginWindowSeconds; }

    public void setAccountLoginWindowSeconds(int accountLoginWindowSeconds) { this.accountLoginWindowSeconds = accountLoginWindowSeconds; }

    public List<Route> getRoutes() { return routes; }

    public void setRoutes(List<Route> routes) { this.routes = routes; }

    /** One protected path pattern with optional limit and window overrides. */
    public static class Route {

        private String pattern;

        private Integer limit;

        private Integer windowSeconds;

        public int limitOr(int fallback) {
            return limit == null ? fallback : limit;
        }

        public int windowSecondsOr(int fallback) {
            return windowSeconds == null ? fallback : windowSeconds;
        }

        public String getPattern() { return pattern; }

        public void setPattern(String pattern) { this.pattern = pattern; }

        public Integer getLimit() { return limit; }

        public void setLimit(Integer limit) { this.limit = limit; }

        public Integer getWindowSeconds() { return windowSeconds; }

        public void setWindowSeconds(Integer windowSeconds) { this.windowSeconds = windowSeconds; }
    }

    private static Route route(String pattern, int limit, int windowSeconds) {
        Route route = new Route();
        route.setPattern(pattern);
        route.setLimit(limit);
        route.setWindowSeconds(windowSeconds);
        return route;
    }
}

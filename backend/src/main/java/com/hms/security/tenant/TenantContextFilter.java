package com.hms.security.tenant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;

import com.hms.security.AuthenticatedUser;
import com.hms.modules.auth.service.TenantHostResolver;
import com.hms.modules.auth.service.TenantHostResolver.HostResolution;
import com.hms.modules.auth.service.TenantHostResolver.HostType;
/** Binds validated identity only after bearer authentication; always clears pooled threads. */
public class TenantContextFilter extends OncePerRequestFilter {
    private static final Logger LOG = LoggerFactory.getLogger(TenantContextFilter.class);
    private final TenantHostResolver tenantHostResolver;

    public TenantContextFilter(TenantHostResolver tenantHostResolver) {
        this.tenantHostResolver = tenantHostResolver;
    }

    /** Retained for focused legacy filter tests that do not exercise host resolution. */
    public TenantContextFilter() {
        this.tenantHostResolver = null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Map<String, String> previousMdc = MDC.getCopyOfContextMap();
        long started = System.nanoTime();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        try {
            TenantContextHolder.clear();
            if (authentication != null && authentication.isAuthenticated()
                    && authentication.getPrincipal() instanceof AuthenticatedUser user) {
                HostResolution host = tenantHostResolver == null ? null
                        : tenantHostResolver.classify(request.getServerName());
                boolean platformIdentity = user.organizationId() == null && user.hasRole("SUPER_ADMIN");
                boolean platformHost = host == null || host.type() == HostType.PLATFORM;
                boolean hostMatchesIdentity = host == null
                        || (platformHost && platformIdentity)
                        || (host.type() == HostType.TENANT && !platformIdentity
                                && host.organizationId().equals(user.organizationId()));
                if (!hostMatchesIdentity) {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN,
                            "Request host does not match the authenticated user scope");
                    return;
                }
                TenantContextHolder.set(user.tenant());
                put("userId", user.userId());
                put("organizationId", user.organizationId());
                put("branchId", user.branchId());
            }
            chain.doFilter(request, response);
        } finally {
            // Log the route template, never query strings, bodies, credentials or bearer tokens.
            Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            LOG.info("operation={} {} durationMs={} result={}", request.getMethod(),
                    pattern == null ? "unmapped" : pattern, (System.nanoTime() - started) / 1_000_000, response.getStatus());
            TenantContextHolder.clear();
            if (previousMdc == null) MDC.clear(); else MDC.setContextMap(previousMdc);
        }
    }

    private static void put(String key, Object value) {
        if (value != null) MDC.put(key, value.toString());
    }
}

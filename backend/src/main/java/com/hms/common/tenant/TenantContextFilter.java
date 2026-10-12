package com.hms.common.tenant;

import com.hms.common.security.AuthenticatedUser;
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

/** Binds validated identity only after bearer authentication; always clears pooled threads. */
public class TenantContextFilter extends OncePerRequestFilter {
    private static final Logger LOG = LoggerFactory.getLogger(TenantContextFilter.class);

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
                TenantContextHolder.set(user.tenant());
                put("userId", user.userId());
                put("companyId", user.companyId());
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

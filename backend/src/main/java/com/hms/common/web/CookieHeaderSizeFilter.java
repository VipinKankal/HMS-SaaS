package com.hms.common.web;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class CookieHeaderSizeFilter extends OncePerRequestFilter {

    static final String OVERSIZE_COOKIE_HEADER_METRIC = "hms.http.request.cookie.header.oversize";
    private static final Logger LOG = LoggerFactory.getLogger(CookieHeaderSizeFilter.class);
    private static final String COOKIE_HEADER = "Cookie";

    private final int warningThresholdBytes;
    private final ObjectProvider<MeterRegistry> meterRegistry;

    public CookieHeaderSizeFilter(
            @Value("${hms.security.cookie-header-warning-threshold-bytes:6144}") int warningThresholdBytes,
            ObjectProvider<MeterRegistry> meterRegistry) {
        if (warningThresholdBytes < 1) {
            throw new IllegalArgumentException("Cookie header warning threshold must be positive");
        }
        this.warningThresholdBytes = warningThresholdBytes;
        this.meterRegistry = meterRegistry;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        long cookieHeaderBytes = cookieHeaderBytes(request);
        if (cookieHeaderBytes > warningThresholdBytes) {
            Object requestIdAttribute = request.getAttribute(RequestIdFilter.REQUEST_ATTRIBUTE);
            String requestId = requestIdAttribute instanceof String value ? value : "unknown";
            LOG.warn("event=cookie_header_size_exceeded requestId={} host={} cookieHeaderBytes={} thresholdBytes={}",
                    requestId, request.getServerName(), cookieHeaderBytes, warningThresholdBytes);
            MeterRegistry registry = meterRegistry.getIfAvailable();
            if (registry != null) {
                registry.counter(OVERSIZE_COOKIE_HEADER_METRIC).increment();
            }
        }
        filterChain.doFilter(request, response);
    }

    private static long cookieHeaderBytes(HttpServletRequest request) {
        Enumeration<String> values = request.getHeaders(COOKIE_HEADER);
        long bytes = 0;
        boolean first = true;
        while (values != null && values.hasMoreElements()) {
            String value = values.nextElement();
            if (!first) {
                bytes += 2;
            }
            if (value != null) {
                bytes += value.getBytes(StandardCharsets.UTF_8).length;
            }
            first = false;
        }
        return bytes;
    }
}

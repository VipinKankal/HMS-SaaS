package com.hms.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import com.hms.common.response.ApiErrorResponseWriter;
/**
 * Establishes one validated request identifier for the complete HTTP request lifecycle.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String HEADER_NAME = "X-Request-Id";
    public static final String REQUEST_ATTRIBUTE = "requestId";
    private static final Pattern CANONICAL_UUID = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

    private final ApiErrorResponseWriter errorResponseWriter;

    public RequestIdFilter(ApiErrorResponseWriter errorResponseWriter) {
        this.errorResponseWriter = errorResponseWriter;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String suppliedRequestId = request.getHeader(HEADER_NAME);
        String effectiveRequestId = UUID.randomUUID().toString();
        boolean suppliedRequestIdIsInvalid = suppliedRequestId != null
                && !CANONICAL_UUID.matcher(suppliedRequestId).matches();

        if (suppliedRequestId != null && !suppliedRequestIdIsInvalid) {
            effectiveRequestId = suppliedRequestId;
        }

        response.setHeader(HEADER_NAME, effectiveRequestId);
        request.setAttribute(REQUEST_ATTRIBUTE, effectiveRequestId);
        MDC.put(REQUEST_ATTRIBUTE, effectiveRequestId);

        try {
            if (suppliedRequestIdIsInvalid) {
                writeInvalidRequestIdResponse(request, response);
                return;
            }
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(REQUEST_ATTRIBUTE);
        }
    }

    private void writeInvalidRequestIdResponse(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        errorResponseWriter.write(request, response, HttpStatus.BAD_REQUEST,
                "INVALID_REQUEST_ID", "X-Request-Id must be a canonical UUID.");
    }
}

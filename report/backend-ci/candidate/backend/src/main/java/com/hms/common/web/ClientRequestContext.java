package com.hms.common.web;


import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Reads advisory client metadata from the current HTTP request. Forwarding headers are
 * attacker-controlled unless a trusted proxy rewrites the remote address, so only the
 * container-resolved remote address is used. Metadata is never used for authorization.
 */
public final class ClientRequestContext {

    private static final int IP_MAX_LENGTH = 100;

    private ClientRequestContext() { }

    public static String currentIp() {
        HttpServletRequest request = currentRequest();
        if (request == null) {
            return null;
        }
        return truncate(request.getRemoteAddr(), IP_MAX_LENGTH);
    }

    public static String currentUserAgent() {
        HttpServletRequest request = currentRequest();
        return request == null ? null : request.getHeader("User-Agent");
    }

    private static HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
package com.hms.modules.audit.service;


import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.entity.LoginAuditLog;
import com.hms.modules.audit.repository.LoginAuditLogRepository;
import com.hms.common.web.RequestIdFilter;
/**
 * Records authentication events (login/logout/refresh/change-password) independently of the
 * primary transaction so failures are still captured.
 */
@Service
public class LoginAuditService {

    private final LoginAuditLogRepository repository;

    public LoginAuditService(LoginAuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(UUID userId,
                       UUID organizationId,
                       String emailAttempted,
                       String eventType,
                       boolean success,
                       String failureReason) {
        LoginAuditLog log = new LoginAuditLog();
        log.setUserId(userId);
        log.setOrganizationId(organizationId);
        log.setEmailAttempted(emailAttempted);
        log.setEventType(eventType);
        log.setSuccess(success);
        log.setFailureReason(failureReason);
        log.setCreatedAt(Instant.now());
        HttpServletRequest request = currentRequest();
        if (request != null) {
            log.setIpAddress(clientIp(request));
            log.setUserAgent(request.getHeader("User-Agent"));
            Object requestId = request.getAttribute(RequestIdFilter.REQUEST_ATTRIBUTE);
            if (requestId instanceof String value) {
                log.setRequestId(value);
            }
        }
        repository.save(log);
    }

    private static HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }

    private static String clientIp(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}

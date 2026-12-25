package com.hms.modules.audit.service;


import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.hms.modules.audit.entity.AuditLog;
import com.hms.modules.audit.repository.AuditLogRepository;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import com.hms.common.web.RequestIdFilter;
/**
 * Transactional audit writer. A business mutation and its audit event commit together.
 */
@Service
public class AuditService {

    private final AuditLogRepository repository;
    private final AuthorizationService authorizationService;
    private final ObjectMapper objectMapper;

    public AuditService(AuditLogRepository repository,
                        AuthorizationService authorizationService,
                        ObjectMapper objectMapper) {
        this.repository = repository;
        this.authorizationService = authorizationService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void record(AuditEntry entry) {
        AuditLog log = new AuditLog();
        authorizationService.currentUserOptional().ifPresent(user -> applyIdentity(log, user));
        if (log.getOrganizationId() == null) {
            com.hms.security.tenant.TenantContextHolder.current().ifPresent(tenant -> {
                log.setOrganizationId(tenant.organizationId());
                log.setBranchId(tenant.branchId());
                log.setUserId(tenant.userId());
            });
        }
        if (log.getUserId() == null && entry.userId() != null) log.setUserId(entry.userId());
        if (log.getOrganizationId() == null) log.setOrganizationId(entry.organizationId());
        if (log.getBranchId() == null) log.setBranchId(entry.branchId());
        log.setPatientId(entry.patientId());
        log.setAction(entry.action());
        log.setModule(entry.module());
        log.setEntityType(entry.entityType());
        log.setEntityId(entry.entityId());
        log.setOldValues(toJson(entry.oldValues()));
        log.setNewValues(toJson(entry.newValues()));
        log.setCreatedAt(Instant.now());
        applyRequestContext(log);
        repository.save(log);
    }

    @Transactional
    public void recordRecoveryRevocation(UUID organizationId, UUID sessionOwnerUserId,
                                         UUID sessionId, java.util.Map<String, Object> snapshot) {
        AuditLog log = new AuditLog();
        log.setOrganizationId(organizationId);
        log.setBranchId(null);
        log.setUserId(null);
        log.setAction("SESSION_REVOKED");
        log.setModule("AUTH_SESSION");
        log.setEntityType("HospitalSession");
        log.setEntityId(sessionId);
        java.util.Map<String, Object> recoverySnapshot = new java.util.LinkedHashMap<>(snapshot);
        recoverySnapshot.put("actorType", "RECOVERY_PROOF_HOLDER");
        recoverySnapshot.put("sessionOwnerUserId", sessionOwnerUserId);
        log.setOldValues(toJson(java.util.Collections.singletonMap("revokedAt", null)));
        log.setNewValues(toJson(recoverySnapshot));
        log.setCreatedAt(Instant.now());
        applyRequestContext(log);
        repository.save(log);
    }

    @Transactional
    public void recordCrossDoctorReportView(
            String entityType,
            UUID entityId,
            UUID patientId,
            UUID reportId,
            UUID orderId,
            UUID orderingDoctorId,
            UUID viewerDoctorId,
            UUID organizationId,
            UUID branchId,
            UUID sessionId) {
        AuthenticatedUser user = authorizationService.currentUser();
        if (sessionId == null || entityId == null) {
            throw new IllegalArgumentException("A session and diagnostic target are required for access audit");
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("viewer_doctor_id", viewerDoctorId);
        details.put("ordering_doctor_id", orderingDoctorId);
        details.put("ordering_doctor_attribution",
                orderingDoctorId == null ? "UNKNOWN_OR_EXTERNAL" : "RESOLVED");
        details.put("patient_id", patientId);
        details.put("report_id", reportId);
        details.put("order_id", orderId);
        details.put("organization_id", organizationId);
        details.put("branch_id", branchId);
        details.put("access_scope", "CROSS_DOCTOR_READ_ONLY");
        details.put("session_id", sessionId);
        HttpServletRequest request = currentRequest();
        String ipAddress = request == null ? null : clientIp(request);
        String userAgent = request == null ? null : request.getHeader("User-Agent");
        Object requestId = request == null ? null : request.getAttribute(RequestIdFilter.REQUEST_ATTRIBUTE);
        repository.insertCrossDoctorReportView(
                UUID.randomUUID(), organizationId, branchId, user.userId(), patientId,
                entityType, entityId, toJson(details), ipAddress, userAgent,
                requestId instanceof String value ? value : null, sessionId);
    }

    private static void applyIdentity(AuditLog log, AuthenticatedUser user) {
        log.setOrganizationId(user.organizationId());
        log.setBranchId(user.branchId());
        log.setUserId(user.userId());
    }

    private static void applyRequestContext(AuditLog log) {
        HttpServletRequest request = currentRequest();
        if (request == null) {
            return;
        }
        log.setIpAddress(clientIp(request));
        log.setUserAgent(request.getHeader("User-Agent"));
        Object requestId = request.getAttribute(RequestIdFilter.REQUEST_ATTRIBUTE);
        if (requestId instanceof String value) {
            log.setRequestId(value);
        }
    }

    private static HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }

    private static String clientIp(HttpServletRequest request) {
        // A trusted reverse proxy may normalize remoteAddr at the container layer.
        // Untrusted Forwarded headers must never forge an audit identity.
        return request.getRemoteAddr();
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            com.fasterxml.jackson.databind.JsonNode tree = objectMapper.valueToTree(value);
            redact(tree);
            return objectMapper.writeValueAsString(tree);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Audit snapshot could not be serialized", exception);
        }
    }

    private static void redact(com.fasterxml.jackson.databind.JsonNode node) {
        if (node.isObject()) {
            var object = (com.fasterxml.jackson.databind.node.ObjectNode) node;
            var names = new java.util.ArrayList<String>();
            object.fieldNames().forEachRemaining(names::add);
            for (String name : names) {
                String key = name.replaceAll("[^A-Za-z]", "").toLowerCase(java.util.Locale.ROOT);
                if (key.contains("password") || key.contains("secret") || key.contains("token")
                        || key.equals("otp") || key.equals("cvv") || key.equals("authorization")
                        || key.contains("credential") || key.equals("apikey")) object.put(name, "[REDACTED]");
                else redact(object.get(name));
            }
        } else if (node.isArray()) node.forEach(AuditService::redact);
    }

    /**
     * Audit payload for a single recorded action.
     */
    public record AuditEntry(
            String module,
            String action,
            String entityType,
            UUID entityId,
            UUID patientId,
            UUID organizationId,
            UUID branchId,
            UUID userId,
            Object oldValues,
            Object newValues
    ) {
        public static AuditEntry of(String module, String action, String entityType, UUID entityId) {
            return new AuditEntry(module, action, entityType, entityId, null, null, null, null, null, null);
        }

        public AuditEntry withPatient(UUID patientId) {
            return new AuditEntry(module, action, entityType, entityId, patientId,
                    organizationId, branchId, userId, oldValues, newValues);
        }

        public AuditEntry withOrganization(UUID organizationId) {
            return new AuditEntry(module, action, entityType, entityId, patientId,
                    organizationId, branchId, userId, oldValues, newValues);
        }

        public AuditEntry withBranch(UUID branchId) {
            return new AuditEntry(module, action, entityType, entityId, patientId,
                    organizationId, branchId, userId, oldValues, newValues);
        }

        public AuditEntry withSnapshot(Object oldValues, Object newValues) {
            return new AuditEntry(module, action, entityType, entityId, patientId,
                    organizationId, branchId, userId, oldValues, newValues);
        }
    }
}

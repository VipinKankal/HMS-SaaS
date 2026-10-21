package com.hms.modules.audit.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.audit.entity.AuditLog;
public record AuditLogResponse(UUID id, UUID companyId, UUID organizationId, UUID branchId,
        UUID userId, UUID patientId, String action, String module, String entityType, UUID entityId,
        String oldValues, String newValues, String ipAddress, String userAgent, String requestId, Instant timestamp) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(log.getId(), log.getCompanyId(), log.getOrganizationId(), log.getBranchId(),
                log.getUserId(), log.getPatientId(), log.getAction(), log.getModule(), log.getEntityType(), log.getEntityId(),
                log.getOldValues(), log.getNewValues(), log.getIpAddress(), log.getUserAgent(), log.getRequestId(), log.getCreatedAt());
    }
}

package com.hms.audit.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

import com.hms.audit.entity.LoginAuditLog;
public interface LoginAuditLogRepository extends JpaRepository<LoginAuditLog, UUID> {
}
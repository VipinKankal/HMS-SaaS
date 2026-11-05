package com.hms.modules.audit.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.hms.modules.audit.entity.LoginAuditLog;
public interface LoginAuditLogRepository extends JpaRepository<LoginAuditLog, UUID>, JpaSpecificationExecutor<LoginAuditLog> { }

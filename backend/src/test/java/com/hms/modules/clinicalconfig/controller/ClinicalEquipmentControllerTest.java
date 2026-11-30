package com.hms.modules.clinicalconfig.controller;

import com.hms.common.code.ServiceCodeService;
import com.hms.modules.audit.service.AuditService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClinicalEquipmentControllerTest {

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private AuthorizationService authorization;

    @Mock
    private ServiceCodeService serviceCodes;

    @Mock
    private AuditService auditService;

    @Test
    void createUsesJdbcCompatibleTimestampsAndAuditsTheEquipment() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
        when(authorization.currentUserId()).thenReturn(userId);
        when(serviceCodes.next("LE")).thenReturn("LE001");

        var response = new ClinicalEquipmentController(jdbc, authorization, serviceCodes, auditService)
                .create(new ClinicalEquipmentController.ClinicalEquipmentRequest(
                        "  Hematology Analyzer  ", "  Hematology analyzer  ",
                        "  CBC analyzer  ", "INACTIVE", "LABORATORY"), "request-1");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().data().status()).isEqualTo("INACTIVE");
        verify(jdbc).update(
                contains("insert into clinical_equipment"),
                any(UUID.class),
                eq(organizationId),
                eq(branchId),
                eq("LABORATORY"),
                eq("LE001"),
                eq("Hematology Analyzer"),
                eq("Hematology analyzer"),
                eq("CBC analyzer"),
                eq("INACTIVE"),
                eq(userId),
                any(Timestamp.class),
                any(Timestamp.class));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }
}

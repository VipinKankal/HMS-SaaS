package com.hms.modules.laboratory.controller;

import com.hms.common.code.ServiceCodeService;
import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.ConflictException;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.http.HttpStatus;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LabTestCategoryControllerTest {

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private AuthorizationService authorization;

    @Mock
    private ServiceCodeService serviceCodes;

    @Mock
    private AuditService auditService;

    @Test
    void archiveDeactivatesCategoryUsingJdbcTimestampAndRetainsRecord() {
        UUID organizationId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        var existing = new LabTestCategoryController.LabTestCategoryResponse(
                categoryId, "LC001", "Hematology", null, "ACTIVE", createdAt, createdAt);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(jdbc.query(
                anyString(),
                ArgumentMatchers.<RowMapper<LabTestCategoryController.LabTestCategoryResponse>>any(),
                eq(categoryId),
                eq(organizationId)))
                .thenReturn(List.of(existing));

        var response = new LabTestCategoryController(jdbc, authorization, serviceCodes, auditService)
                .delete(categoryId,
                        new LabTestCategoryController.LabTestCategoryStatusRequest("ARCHIVED", "Test retired"),
                        "request-1");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().data().status()).isEqualTo("ARCHIVED");
        verify(jdbc).update(
                contains("set status = ?, deleted_at = ?"),
                eq("INACTIVE"),
                any(Timestamp.class),
                any(Timestamp.class),
                eq(categoryId),
                eq(organizationId));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void archiveRejectsCategoryUsedByAnActiveTestThroughDirectApi() {
        UUID organizationId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        var existing = new LabTestCategoryController.LabTestCategoryResponse(
                categoryId, "LC001", "Hematology", null, "ACTIVE", createdAt, createdAt);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(jdbc.query(
                anyString(),
                ArgumentMatchers.<RowMapper<LabTestCategoryController.LabTestCategoryResponse>>any(),
                eq(categoryId),
                eq(organizationId)))
                .thenReturn(List.of(existing));
        when(jdbc.queryForObject(contains("from lab_test_masters"), eq(Boolean.class),
                eq(organizationId), eq(categoryId))).thenReturn(true);

        assertThatThrownBy(() -> new LabTestCategoryController(jdbc, authorization, serviceCodes, auditService)
                .delete(categoryId,
                        new LabTestCategoryController.LabTestCategoryStatusRequest("ARCHIVED", "Test retired"),
                        "request-1"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("laboratory tests");

        verify(jdbc, org.mockito.Mockito.never()).update(contains("set status = ? and deleted_at"),
                eq("INACTIVE"), any(Timestamp.class), any(Timestamp.class), eq(categoryId), eq(organizationId));
        org.mockito.Mockito.verify(auditService, org.mockito.Mockito.never())
                .record(any(AuditService.AuditEntry.class));
    }

    @Test
    void updateCannotChangeStatusOutsideTheReasonedStatusWorkflow() {
        UUID organizationId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
        var existing = new LabTestCategoryController.LabTestCategoryResponse(
                categoryId, "LC001", "Hematology", null, "ACTIVE", createdAt, createdAt);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(jdbc.query(
                anyString(),
                ArgumentMatchers.<RowMapper<LabTestCategoryController.LabTestCategoryResponse>>any(),
                eq(categoryId),
                eq(organizationId)))
                .thenReturn(List.of(existing));
        when(jdbc.queryForObject(contains("lower(name)"), eq(Boolean.class),
                eq(organizationId), eq("Hematology"), eq(categoryId))).thenReturn(false);

        assertThatThrownBy(() -> new LabTestCategoryController(jdbc, authorization, serviceCodes, auditService)
                .update(categoryId,
                        new LabTestCategoryController.LabTestCategoryRequest(
                                "Hematology", null, "INACTIVE"),
                        "request-1"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("status workflow");

        org.mockito.Mockito.verify(auditService, org.mockito.Mockito.never())
                .record(any(AuditService.AuditEntry.class));
    }
}

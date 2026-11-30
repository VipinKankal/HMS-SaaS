package com.hms.modules.ipd;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.ipd.service.FacilitySetupService;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FacilitySetupServiceTest {
    @Mock JdbcTemplate jdbc;
    @Mock AuthorizationService auth;
    @Mock AuditService audit;
    FacilitySetupService service;
    UUID branchId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new FacilitySetupService(jdbc, auth, audit);
    }

    @Test
    void branchWithoutAnActiveOrCompletedBatchReturnsNotStarted() {
        when(auth.requireBranchId()).thenReturn(branchId);
        when(auth.currentUserId()).thenReturn(userId);
        FacilitySetupService.Setup setup = service.get();

        assertThat(setup.setupStatus()).isEqualTo("NOT_STARTED");
        assertThat(setup.setupId()).isNull();
        assertThat(setup.canComplete()).isFalse();
    }

    @Test
    void anotherAdminCannotReadAnIncompleteFacilityRecord() {
        UUID setupId = UUID.randomUUID();
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(auth.hasRole("HOSPITAL_ADMIN")).thenReturn(true);
        when(auth.currentUserId()).thenReturn(userId);

        assertThatThrownBy(() -> service.requireRecordVisible(setupId, UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Facility record not found");
    }

    @Test
    void legacyRecordsWithoutABatchRemainVisible() {
        service.requireRecordVisible(null, null);

        verifyNoInteractions(jdbc);
    }
}

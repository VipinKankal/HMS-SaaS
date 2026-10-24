package com.hms.modules.receptionist.service;

import com.hms.modules.ipd.repository.AdmissionRepository;
import com.hms.modules.ipd.repository.BedRepository;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ReceptionistIpdReadServiceTest {
    private final AdmissionRepository admissionRepository = mock(AdmissionRepository.class);
    private final BedRepository bedRepository = mock(BedRepository.class);
    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final ReceptionistIpdReadService service = new ReceptionistIpdReadService(
            admissionRepository, bedRepository, authorization);

    @Test
    void admissionLookupUsesAuthenticatedOrganizationAndBranch() {
        UUID org = UUID.randomUUID();
        UUID branch = UUID.randomUUID();
        when(authorization.requireOrganizationId()).thenReturn(org);
        when(authorization.requireBranchId()).thenReturn(branch);
        when(admissionRepository.searchByOrgAndBranch(eq(org), eq(branch), isNull(), isNull(), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        service.admissions(null, 0, 25);

        verify(authorization).requirePermission("RECEP_ADMISSION_VIEW");
        verify(admissionRepository).searchByOrgAndBranch(eq(org), eq(branch), isNull(), isNull(), isNull(), any());
    }

    @Test
    void bedLookupUsesAuthenticatedOrganizationAndBranch() {
        UUID org = UUID.randomUUID();
        UUID branch = UUID.randomUUID();
        when(authorization.requireOrganizationId()).thenReturn(org);
        when(authorization.requireBranchId()).thenReturn(branch);
        when(bedRepository.searchByOrgAndBranch(eq(org), eq(branch), isNull(), isNull(), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        service.beds(null, 0, 25);

        verify(authorization).requirePermission("RECEP_BED_VIEW");
        verify(bedRepository).searchByOrgAndBranch(eq(org), eq(branch), isNull(), isNull(), isNull(), any());
    }
}

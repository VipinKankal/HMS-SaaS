package com.hms.modules.hospitalurl.service;

import com.hms.common.exception.ConflictException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.auth.service.TenantUrlBuilder;
import com.hms.modules.branch.entity.Branch;
import com.hms.modules.branch.repository.BranchRepository;
import com.hms.modules.hospitalurl.dto.HospitalUrlUpdateRequest;
import com.hms.modules.hospitalurl.entity.HospitalUrl;
import com.hms.modules.hospitalurl.repository.HospitalUrlHistoryRepository;
import com.hms.modules.hospitalurl.repository.HospitalUrlRepository;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class HospitalUrlServiceTest {
    final UUID organizationId = UUID.randomUUID();
    final HospitalUrlRepository urls = mock(HospitalUrlRepository.class);
    final HospitalUrlHistoryRepository history = mock(HospitalUrlHistoryRepository.class);
    final AuthorizationService authorization = mock(AuthorizationService.class);
    final BranchRepository branches = mock(BranchRepository.class);
    final OrganizationRepository organizations = mock(OrganizationRepository.class);
    final TenantUrlBuilder builder = mock(TenantUrlBuilder.class);
    final HospitalUrlService service = new HospitalUrlService(urls, history, authorization,
            mock(AuditService.class), branches, builder, organizations);
    HospitalUrl url;

    @BeforeEach void setup() {
        url = new HospitalUrl();
        url.setId(UUID.randomUUID());
        url.setOrganizationId(organizationId);
        url.setUrlSlug("hospital");
        when(urls.findByOrganizationId(organizationId)).thenReturn(Optional.of(url));
        when(urls.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    Branch branch(boolean main, String setup) {
        Branch branch = new Branch();
        branch.setMainBranch(main);
        branch.setSetupStatus(setup);
        branch.setStatus("INACTIVE");
        return branch;
    }

    @ParameterizedTest @ValueSource(strings = {"RESERVED", "LOCKED"})
    void pendingMainCannotActivateEvenWithCompletedAdditionalBranch(String status) {
        url.setStatus(status);
        when(branches.findByOrganizationIdOrderByNameAsc(organizationId)).thenReturn(List.of(
                branch(true, Branch.SETUP_PENDING), branch(false, Branch.SETUP_COMPLETED)));
        assertThrows(ConflictException.class, () -> transition(status));
        assertEquals(status, url.getStatus());
        verify(urls, never()).save(any());
        verifyNoInteractions(history);
    }

    @ParameterizedTest @ValueSource(strings = {"RESERVED", "LOCKED"})
    void completedMainCanActivateRegardlessOfOperationalStatus(String status) {
        url.setStatus(status);
        when(branches.findByOrganizationIdOrderByNameAsc(organizationId)).thenReturn(List.of(branch(true, Branch.SETUP_COMPLETED)));
        assertEquals("ACTIVE", transition(status).getStatus());
        verify(history).save(any());
    }

    @Test void missingOrAmbiguousMainFailsClosed() {
        url.setStatus("LOCKED");
        for (List<Branch> candidates : List.of(List.<Branch>of(), List.of(branch(true, Branch.SETUP_COMPLETED), branch(true, Branch.SETUP_COMPLETED)), List.of(branch(true, null)))) {
            when(branches.findByOrganizationIdOrderByNameAsc(organizationId)).thenReturn(candidates);
            assertThrows(ConflictException.class, () -> service.unlockUrl(organizationId));
        }
        verify(urls, never()).save(any());
    }

    @Test void renameIsBlockedWithoutAnyMutation() {
        assertThrows(ConflictException.class, () -> service.updateUrl(organizationId, new HospitalUrlUpdateRequest("new", "hospital")));
        assertEquals("hospital", url.getUrlSlug());
        verify(urls, never()).save(any());
        verifyNoInteractions(history, organizations, builder);
    }

    @Test void staleRenameIsRejected() {
        var failure = assertThrows(ConflictException.class, () -> service.updateUrl(organizationId, new HospitalUrlUpdateRequest("new", "stale")));
        assertTrue(failure.getMessage().contains("Reload"));
        verify(urls, never()).save(any());
    }

    @Test void authorizationRunsBeforeReadingOrMutating() {
        doThrow(new SecurityException()).when(authorization).requireRole("SUPER_ADMIN");
        assertThrows(SecurityException.class, () -> service.activateUrl(organizationId));
        assertThrows(SecurityException.class, () -> service.unlockUrl(organizationId));
        assertThrows(SecurityException.class, () -> service.updateUrl(organizationId, new HospitalUrlUpdateRequest("new", "hospital")));
        verify(urls, never()).findByOrganizationId(any());
        verifyNoInteractions(branches);
    }

    @Test void reserveIgnoresClientAuthority() {
        Organization organization = new Organization();
        organization.setSlug("hospital");
        when(organizations.findById(organizationId)).thenReturn(Optional.of(organization));
        when(builder.loginUrl("hospital")).thenReturn("https://hospital.example.test/login");
        assertEquals("https://hospital.example.test/login", service.reserveUrl(organizationId, "hospital", "https://evil.test").getFullUrl());
    }

    HospitalUrl transition(String status) {
        return "LOCKED".equals(status) ? service.unlockUrl(organizationId) : service.activateUrl(organizationId);
    }
}

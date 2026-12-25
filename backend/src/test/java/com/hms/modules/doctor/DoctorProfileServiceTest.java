package com.hms.modules.doctor;

import com.hms.common.exception.ResourceNotFoundException;
import com.hms.common.exception.ConflictException;
import com.hms.modules.doctor.dto.request.DoctorProfileRequest;
import com.hms.modules.doctor.repository.DoctorProfileRepository;
import com.hms.modules.doctor.service.DoctorAccessService;
import com.hms.modules.doctor.service.DoctorProfileService;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.repository.UserRepository;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DoctorProfileServiceTest {
    private final DoctorProfileRepository doctors = mock(DoctorProfileRepository.class);
    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final DoctorAccessService access = new DoctorAccessService(
            authorization, doctors, users, mock(com.hms.modules.audit.service.AuditService.class));
    private final DoctorProfileService service = new DoctorProfileService(
            doctors, users, access);

    @Test
    void receptionDoctorDirectoryIsScopedToCurrentBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
        when(authorization.hasRole("SUPER_ADMIN")).thenReturn(false);
        when(doctors.findByOrganizationAndBranch(
                eq(organizationId), eq(branchId), eq("ACTIVE"), eq("Cardiology"),
                any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        assertThat(service.list("ACTIVE", "Cardiology", 0, 20).content()).isEmpty();
        verify(doctors).findByOrganizationAndBranch(
                eq(organizationId), eq(branchId), eq("ACTIVE"), eq("Cardiology"),
                any(Pageable.class));
        verify(doctors, never()).search(any(), any(), any(), any(Pageable.class));
    }

    @Test
    void superAdminDoctorDirectoryRetainsHospitalScopedList() {
        UUID organizationId = UUID.randomUUID();
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.hasRole("SUPER_ADMIN")).thenReturn(true);
        when(doctors.search(eq(organizationId), eq("ACTIVE"), eq(null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        assertThat(service.list("ACTIVE", null, 0, 20).content()).isEmpty();
        verify(doctors).search(eq(organizationId), eq("ACTIVE"), eq(null), any(Pageable.class));
    }

    @Test
    void unauthorizedDoctorDetailIsHiddenAcrossBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.requireBranchId()).thenReturn(branchId);
        when(authorization.hasRole("SUPER_ADMIN")).thenReturn(false);
        when(doctors.findById(doctorId)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> service.get(doctorId)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void creatingASecondActiveProfileForOneUserIsRejected() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        User user = mock(User.class);
        when(user.getOrganizationId()).thenReturn(organizationId);
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(users.findById(userId)).thenReturn(java.util.Optional.of(user));
        when(users.existsById(userId)).thenReturn(true);
        when(doctors.existsByUserIdAndStatus(userId, "ACTIVE")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new DoctorProfileRequest(
                userId, null, null, null, null, null, null, "ACTIVE")))
                .isInstanceOf(ConflictException.class)
                .satisfies(error -> assertThat(((ConflictException) error).getCode())
                        .isEqualTo("DOCTOR_PROFILE_ALREADY_ACTIVE"));
        verify(doctors, never()).save(any());
    }
}

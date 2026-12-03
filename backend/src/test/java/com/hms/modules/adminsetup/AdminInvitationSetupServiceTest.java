package com.hms.modules.adminsetup;

import com.hms.common.exception.ConflictException;
import com.hms.modules.adminsetup.service.AdminInvitationSetupService;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.invitation.entity.HospitalOwnerInvitation;
import com.hms.modules.invitation.repository.HospitalOwnerInvitationRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminInvitationSetupServiceTest {

    @Mock private UserRepository users;
    @Mock private UserCredentialRepository credentials;
    @Mock private HospitalOwnerInvitationRepository invitations;
    @Mock private AuditService audit;
    @Mock private PasswordEncoder passwordEncoder;

    @Test
    void rejectsRevokedInvitation() {
        HospitalOwnerInvitation invitation = invitation("REVOKED");
        when(invitations.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(invitation));
        AdminInvitationSetupService service = new AdminInvitationSetupService(
                users, credentials, invitations, audit, passwordEncoder);

        assertThatThrownBy(() -> service.setupPassword("token", "admin@example.com",
                "Password123!", "Admin", "User"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("not available");
    }

    @Test
    void rejectsInvitationForExistingAccount() {
        HospitalOwnerInvitation invitation = invitation(HospitalOwnerInvitation.STATUS_PENDING);
        when(invitations.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(invitation));
        when(users.existsByEmailIgnoreCaseAndOrganizationId("admin@example.com", invitation.getOrganizationId()))
                .thenReturn(true);
        AdminInvitationSetupService service = new AdminInvitationSetupService(
                users, credentials, invitations, audit, passwordEncoder);

        assertThatThrownBy(() -> service.setupPassword("token", "admin@example.com",
                "Password123!", "Admin", "User"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");
    }

    private HospitalOwnerInvitation invitation(String status) {
        HospitalOwnerInvitation invitation = new HospitalOwnerInvitation();
        invitation.setId(UUID.randomUUID());
        invitation.setOrganizationId(UUID.randomUUID());
        invitation.setEmail("admin@example.com");
        invitation.setStatus(status);
        invitation.setExpiresAt(Instant.now().plusSeconds(3600));
        return invitation;
    }
}

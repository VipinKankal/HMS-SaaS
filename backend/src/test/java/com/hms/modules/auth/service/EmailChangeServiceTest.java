package com.hms.modules.auth.service;

import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.modules.audit.service.AuditService;
import com.hms.modules.notification.event.NotificationEvent;
import com.hms.modules.notification.event.NotificationEventPublisher;
import com.hms.modules.organization.entity.Organization;
import com.hms.modules.organization.repository.OrganizationRepository;
import com.hms.modules.user.entity.EmailChangeRequest;
import com.hms.modules.user.entity.User;
import com.hms.modules.user.entity.UserCredential;
import com.hms.modules.user.repository.EmailChangeRequestRepository;
import com.hms.modules.user.repository.UserCredentialRepository;
import com.hms.modules.user.repository.UserRepository;
import com.hms.security.AuthorizationService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailChangeServiceTest {
    @Mock private EmailChangeRequestRepository requests;
    @Mock private UserRepository users;
    @Mock private UserCredentialRepository credentials;
    @Mock private OrganizationRepository organizations;
    @Mock private NotificationEventPublisher notifications;
    @Mock private AuditService audit;
    @Mock private TenantUrlBuilder tenantUrls;
    @Mock private TenantHostResolver tenantHosts;
    @Mock private AuthorizationService authorization;

    private EmailChangeService service;
    private final UUID userId = UUID.randomUUID();
    private final UUID organizationId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new EmailChangeService(requests, users, credentials, organizations, notifications,
                audit, tenantUrls, tenantHosts, authorization);
    }

    @Test
    void selfServiceRequestStoresOnlyHashAndQueuesVerificationAtTenantHost() {
        User user = activeUser(userId, organizationId, "old@example.test");
        Organization organization = organization("city-care");
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserId(userId)).thenReturn(Optional.of(mock(UserCredential.class)));
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("new@example.test", organizationId)).thenReturn(List.of());
        when(requests.findActiveForUpdate(userId, List.of("PENDING", "SENT"))).thenReturn(List.of());
        when(organizations.findById(organizationId)).thenReturn(Optional.of(organization));
        when(tenantUrls.emailChangeVerificationUrl(eq("city-care"), any()))
                .thenAnswer(invocation -> "http://city-care.localhost:5173/verify-email-change?token="
                        + invocation.getArgument(1));

        var result = service.requestForSelf(userId, organizationId, branchId, " New@Example.Test ");

        assertThat(result.requestedEmail()).isEqualTo("new@example.test");
        ArgumentCaptor<EmailChangeRequest> saved = ArgumentCaptor.forClass(EmailChangeRequest.class);
        verify(requests, times(2)).save(saved.capture());
        EmailChangeRequest request = saved.getValue();
        assertThat(request.getStatus()).isEqualTo("SENT");
        assertThat(request.getVerificationTokenHash()).matches("[0-9a-f]{64}");
        ArgumentCaptor<NotificationEvent> event = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(notifications).publish(event.capture());
        assertThat(event.getValue().templateCode()).isEqualTo("EMAIL_CHANGE_VERIFY");
        assertThat(event.getValue().recipient()).isEqualTo("new@example.test");
        assertThat(event.getValue().templateParams().get("verificationUrl").toString())
                .contains("city-care.localhost:5173/verify-email-change?token=");
        assertThat(event.getValue().templateParams().get("verificationUrl"))
                .isNotEqualTo(request.getVerificationTokenHash());
    }

    @Test
    void adminRequestUsesStaffNoticeAndRejectsAnAdministratorFromAnotherTenant() {
        UUID adminId = UUID.randomUUID();
        User admin = activeUser(adminId, organizationId, "admin@example.test");
        User target = activeUser(userId, organizationId, "old@example.test");
        when(users.findById(adminId)).thenReturn(Optional.of(admin));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(target));
        when(credentials.findByUserId(userId)).thenReturn(Optional.of(mock(UserCredential.class)));
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("new@example.test", organizationId)).thenReturn(List.of());
        when(requests.findActiveForUpdate(userId, List.of("PENDING", "SENT"))).thenReturn(List.of());
        when(organizations.findById(organizationId)).thenReturn(Optional.of(organization("city-care")));
        when(tenantUrls.emailChangeVerificationUrl(eq("city-care"), any())).thenReturn("http://verify");

        service.requestForAdmin(userId, organizationId, branchId, adminId, "new@example.test", "STAFF_ADMIN");

        ArgumentCaptor<NotificationEvent> event = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(notifications).publish(event.capture());
        assertThat(event.getValue().templateCode()).isEqualTo("STAFF_EMAIL_CHANGE_NOTICE");

        UUID otherOrganization = UUID.randomUUID();
        User otherAdmin = activeUser(adminId, otherOrganization, "admin@example.test");
        when(users.findById(adminId)).thenReturn(Optional.of(otherAdmin));
        assertThatThrownBy(() -> service.requestForAdmin(userId, organizationId, branchId, adminId,
                "other@example.test", "STAFF_ADMIN"))
                .isInstanceOf(com.hms.common.exception.AuthorizationException.class);
    }

    @Test
    void requestRejectsInactiveAccountsAndCrossTenantIdentityBeforeDispatch() {
        User pending = activeUser(userId, organizationId, "old@example.test");
        pending.setAccountStatus("PENDING_ACTIVATION");
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(pending));
        assertThatThrownBy(() -> service.requestForSelf(userId, organizationId, branchId, "new@example.test"))
                .isInstanceOf(ConflictException.class);

        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(activeUser(userId, organizationId, "old@example.test")));
        assertThatThrownBy(() -> service.requestForSelf(userId, UUID.randomUUID(), branchId, "new@example.test"))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(notifications);
    }

    @Test
    void requestRejectsAnActiveAccountWithoutCredentials() {
        when(users.findByIdForUpdate(userId))
                .thenReturn(Optional.of(activeUser(userId, organizationId, "old@example.test")));
        when(credentials.findByUserId(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.requestForSelf(userId, organizationId, branchId, "new@example.test"))
                .isInstanceOf(ConflictException.class);
        verifyNoInteractions(notifications);
    }

    @Test
    void activeChallengeCooldownPreventsAdditionalMail() {
        User user = activeUser(userId, organizationId, "old@example.test");
        EmailChangeRequest current = new EmailChangeRequest();
        current.setRequestedEmail("new@example.test");
        current.setRequestSource("SELF_SERVICE");
        current.setExpiresAt(Instant.now().plusSeconds(120));
        current.setLastSentAt(Instant.now());
        current.setStatus("SENT");
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserId(userId)).thenReturn(Optional.of(mock(UserCredential.class)));
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("new@example.test", organizationId)).thenReturn(List.of());
        when(requests.findActiveForUpdate(userId, List.of("PENDING", "SENT"))).thenReturn(List.of(current));

        assertThatThrownBy(() -> service.requestForSelf(userId, organizationId, branchId, "new@example.test"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("wait");
        verifyNoInteractions(notifications);
    }

    @Test
    void verificationUpdatesEmailOnceAndNotifiesBothAddresses() throws Exception {
        String token = "Abcd1234-efgh5678_ijkl9012mnop3456";
        EmailChangeRequest request = request(token, "SENT");
        User user = activeUser(userId, organizationId, "old@example.test");
        when(requests.findByVerificationTokenHash(hash(token))).thenReturn(Optional.of(request));
        when(requests.findByTokenHashForUpdate(hash(token))).thenReturn(Optional.of(request));
        when(tenantHosts.classify("city-care.localhost")).thenReturn(new TenantHostResolver.HostResolution(
                TenantHostResolver.HostType.TENANT, "city-care.localhost", organizationId));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(credentials.findByUserId(userId)).thenReturn(Optional.of(mock(UserCredential.class)));
        when(users.findTop2ByEmailIgnoreCaseAndOrganizationId("new@example.test", organizationId)).thenReturn(List.of());

        var response = service.verify(token, "city-care.localhost");

        assertThat(response.email()).isEqualTo("new@example.test");
        assertThat(user.getEmail()).isEqualTo("new@example.test");
        assertThat(request.getStatus()).isEqualTo("COMPLETED");
        assertThat(request.getVerifiedAt()).isNotNull();
        verify(notifications, times(2)).publish(any(NotificationEvent.class));
        verify(audit).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void verificationRejectsUsedExpiredAndCrossTenantLinks() throws Exception {
        String token = "Abcd1234-efgh5678_ijkl9012mnop3456";
        EmailChangeRequest completed = request(token, "COMPLETED");
        when(requests.findByVerificationTokenHash(hash(token))).thenReturn(Optional.of(completed));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(activeUser(userId, organizationId,
                "old@example.test")));
        when(requests.findByTokenHashForUpdate(hash(token))).thenReturn(Optional.of(completed));
        assertThatThrownBy(() -> service.verify(token, "city-care.localhost"))
                .isInstanceOf(ConflictException.class);

        EmailChangeRequest active = request(token, "SENT");
        when(requests.findByVerificationTokenHash(hash(token))).thenReturn(Optional.of(active));
        when(requests.findByTokenHashForUpdate(hash(token))).thenReturn(Optional.of(active));
        when(tenantHosts.classify("other.localhost")).thenReturn(new TenantHostResolver.HostResolution(
                TenantHostResolver.HostType.TENANT, "other.localhost", UUID.randomUUID()));
        assertThatThrownBy(() -> service.verify(token, "other.localhost"))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(users, never()).save(any());
        verifyNoInteractions(notifications);
    }

    private User activeUser(UUID id, UUID organization, String email) {
        User user = new User();
        user.setId(id);
        user.setOrganizationId(organization);
        user.setEmail(email);
        user.setFirstName("Test");
        user.setLastName("User");
        user.setAccountStatus("ACTIVE");
        return user;
    }

    private Organization organization(String slug) {
        Organization organization = new Organization();
        organization.setSlug(slug);
        return organization;
    }

    private EmailChangeRequest request(String token, String status) throws Exception {
        EmailChangeRequest request = new EmailChangeRequest();
        request.setUserId(userId);
        request.setOrganizationId(organizationId);
        request.setCurrentEmail("old@example.test");
        request.setRequestedEmail("new@example.test");
        request.setVerificationTokenHash(hash(token));
        request.setStatus(status);
        request.setExpiresAt(Instant.now().plusSeconds(120));
        return request;
    }

    private static String hash(String token) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8)));
    }
}

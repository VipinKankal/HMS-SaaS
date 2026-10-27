package com.hms.modules.notification;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
import com.hms.security.AuthenticatedUser;
import com.hms.modules.notification.dto.request.NotificationPayload;
import com.hms.modules.notification.dto.request.NotificationRequest;
import com.hms.modules.notification.entity.Notification;
import com.hms.modules.notification.entity.NotificationTemplate;
import com.hms.modules.notification.repository.NotificationLogRepository;
import com.hms.modules.notification.repository.NotificationRepository;
import com.hms.modules.notification.repository.NotificationTemplateRepository;
import com.hms.modules.notification.service.NotificationDispatchService;
import com.hms.modules.notification.service.NotificationService;
import com.hms.modules.notification.service.NotificationTemplateRenderer;
@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock private NotificationRepository repository;
    @Mock private NotificationLogRepository logRepository;
    @Mock private NotificationTemplateRepository templateRepository;
    @Mock private NotificationTemplateRenderer renderer;
    @Mock private NotificationDispatchService dispatchService;
    @Mock private AuthorizationService authorizationService;
    @Mock private AuditService auditService;
    @Mock private JdbcTemplate jdbcTemplate;

    @InjectMocks private NotificationService service;

    private static NotificationRequest directRequest() {
        return new NotificationRequest(null, null, "APPOINTMENT_CREATED", "IN_APP",
                "Title", "Body", null, null, null, null);
    }

    @Test
    void createPersistsPendingNotificationWithServerDerivedTenant() {
        var databaseTime = java.time.Instant.parse("2026-10-26T00:00:00Z");
        when(jdbcTemplate.queryForObject("select clock_timestamp()", java.time.Instant.class))
                .thenReturn(databaseTime);
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(repository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification notification = invocation.getArgument(0);
            notification.setId(UUID.randomUUID());
            return notification;
        });

        var response = service.create(directRequest());

        assertThat(response.title()).isEqualTo("Title");
        assertThat(response.status()).isEqualTo("PENDING");
        assertThat(response.organizationId()).isEqualTo(organizationId);
        assertThat(response.attemptCount()).isZero();
        assertThat(response.createdAt()).isEqualTo(databaseTime);
        verify(authorizationService).requirePermission("NOTIFICATION_SEND");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createRejectsCallerWithoutNotificationSendPermission() {
        doThrow(new AuthorizationException("ACCESS_DENIED", "Missing required permission"))
                .when(authorizationService).requirePermission("NOTIFICATION_SEND");

        assertThatThrownBy(() -> service.create(directRequest()))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void createRendersTemplateIntoTitleAndBody() {
        when(jdbcTemplate.queryForObject("select clock_timestamp()", java.time.Instant.class))
                .thenReturn(java.time.Instant.now());
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        NotificationTemplate template = new NotificationTemplate();
        template.setId(UUID.randomUUID());
        when(templateRepository.findActive(eq("WELCOME"), eq("EMAIL"), eq(organizationId)))
                .thenReturn(Optional.of(template));
        when(renderer.render(eq(template), any())).thenReturn(new NotificationPayload("Rendered", "Rendered body", null));
        when(repository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification notification = invocation.getArgument(0);
            notification.setId(UUID.randomUUID());
            return notification;
        });

        var response = service.create(new NotificationRequest(null, null, "PATIENT_CREATED", "email",
                null, null, "WELCOME", java.util.Map.of("name", "A"), "a@example.test", null));

        assertThat(response.title()).isEqualTo("Rendered");
        assertThat(response.body()).isEqualTo("Rendered body");
        assertThat(response.channel()).isEqualTo("EMAIL");
    }

    @Test
    void createFailsWhenTemplateMissing() {
        UUID organizationId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(templateRepository.findActive(any(), any(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new NotificationRequest(null, null, "X", "EMAIL",
                null, null, "MISSING", null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void listUsesAuthenticatedOrganization() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.currentUserId()).thenReturn(userId);
        Page<Notification> page = new PageImpl<>(List.of(new Notification()));
        when(repository.search(eq(organizationId), eq(userId), any(), eq(userId), any(), any(), eq(false), any(Pageable.class))).thenReturn(page);

        var result = service.list(null, null, 0, 10);

        assertThat(result.content()).hasSize(1);
        verify(repository).search(eq(organizationId), eq(userId), any(), eq(userId), eq("ORG"), any(), eq(false), any(Pageable.class));
    }

    @Test
    void hospitalOwnerInboxUsesOrganizationScopeEvenWhenTokenHasSelectedBranch() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID selectedBranchId = UUID.randomUUID();
        AuthenticatedUser owner = new AuthenticatedUser(
                userId, UUID.randomUUID(), organizationId, selectedBranchId,
                Set.of("HOSPITAL_OWNER"), Set.of(), 0);
        when(authorizationService.currentUserOptional()).thenReturn(Optional.of(owner));
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.currentUserId()).thenReturn(userId);
        when(repository.search(eq(organizationId), eq(userId), eq(null), eq(userId), eq("ORG"),
                any(), eq(false), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.list(null, null, 0, 20);

        verify(repository).search(eq(organizationId), eq(userId), eq(null), eq(userId), eq("ORG"),
                any(), eq(false), any(Pageable.class));
    }

    @Test
    void platformSuperAdminCanAccessOnlyTheirRecipientScopedInboxWithoutOrganizationContext() {
        when(jdbcTemplate.queryForObject("select clock_timestamp()", java.time.Instant.class))
                .thenReturn(java.time.Instant.now());
        UUID userId = UUID.randomUUID();
        AuthenticatedUser platformAdmin = new AuthenticatedUser(
                userId, null, null, null, Set.of("SUPER_ADMIN"), Set.of(), 0);
        when(authorizationService.currentUserOptional()).thenReturn(Optional.of(platformAdmin));
        when(authorizationService.currentUserId()).thenReturn(userId);
        Notification item = new Notification();
        item.setId(UUID.randomUUID());
        item.setUserId(userId);
        Page<Notification> page = new PageImpl<>(List.of(item));
        when(repository.searchPlatformUser(eq(userId), any(), eq(false), any(Pageable.class))).thenReturn(page);
        when(repository.countUnreadForPlatformUser(userId)).thenReturn(1L);
        when(repository.markAllReadForPlatformUser(eq(userId), any())).thenReturn(1);

        var result = service.list(null, null, false, 0, 20);

        assertThat(result.content()).hasSize(1);
        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(service.unreadCount()).isEqualTo(1);
        assertThat(service.markAllRead()).isEqualTo(1);
        assertThat(service.clearAll()).isNotNull();
        verify(repository).searchPlatformUser(eq(userId), any(), eq(false), any(Pageable.class));
        verify(jdbcTemplate).update(contains("'PLATFORM'"), eq(userId), any(), any(), any(), eq(userId));
    }

    @Test
    void clearAllPersistsMonotonicRecipientScopedCursor() {
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        var clearedBefore = java.time.Instant.parse("2026-10-23T12:00:00Z");
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        when(authorizationService.currentUserId()).thenReturn(userId);
        when(jdbcTemplate.queryForObject(contains("on conflict (organization_id, user_id, scope_key)"),
                eq(java.time.Instant.class), any(), eq(organizationId), eq(userId), eq("ORG")))
                .thenReturn(clearedBefore);

        assertThat(service.clearAll()).isEqualTo(clearedBefore);

        verify(jdbcTemplate).queryForObject(contains("greatest(notification_inbox_state.cleared_before"),
                eq(java.time.Instant.class), any(), eq(organizationId), eq(userId), eq("ORG"));
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void clearOnePersistsRecipientSpecificClearOnlyForVisibleNotification() {
        UUID notificationId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Notification notification = new Notification();
        notification.setId(notificationId);
        notification.setOrganizationId(organizationId);
        when(repository.findById(notificationId)).thenReturn(Optional.of(notification));
        when(authorizationService.currentUserId()).thenReturn(userId);
        when(repository.isVisibleInInbox(eq(notificationId), eq(organizationId), eq(userId), isNull(), eq("ORG")))
                .thenReturn(true);
        when(repository.clearForRecipient(notificationId, userId)).thenReturn(1);

        service.clearOne(notificationId);

        verify(authorizationService).requireOrganizationMatch(organizationId);
        verify(repository).clearForRecipient(notificationId, userId);
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void clearOneRejectsNotificationOutsideTheRecipientsInbox() {
        UUID notificationId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Notification notification = new Notification();
        notification.setId(notificationId);
        notification.setOrganizationId(organizationId);
        when(repository.findById(notificationId)).thenReturn(Optional.of(notification));
        when(authorizationService.currentUserId()).thenReturn(userId);
        when(repository.isVisibleInInbox(eq(notificationId), eq(organizationId), eq(userId), isNull(), eq("ORG")))
                .thenReturn(false);

        assertThatThrownBy(() -> service.clearOne(notificationId))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(repository, org.mockito.Mockito.never()).clearForRecipient(notificationId, userId);
    }

    @Test
    void listRejectsAnotherUsersRecipientFilter() {
        UUID otherUser = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.currentUserId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.list(otherUser, null, 0, 10))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void superAdminCannotListAnotherUsersPrivateNotifications() {
        UUID otherUser = UUID.randomUUID();
        when(authorizationService.requireOrganizationId()).thenReturn(UUID.randomUUID());
        when(authorizationService.currentUserId()).thenReturn(UUID.randomUUID());

        assertThatThrownBy(() -> service.list(otherUser, null, 0, 10))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void getRejectsForeignOrganization() {
        UUID foreign = UUID.randomUUID();
        Notification notification = new Notification();
        notification.setId(UUID.randomUUID());
        notification.setOrganizationId(foreign);
        when(repository.findById(notification.getId())).thenReturn(Optional.of(notification));
        doThrow(new AuthorizationException("ORGANIZATION_ACCESS_DENIED", "Resource belongs to a different organization"))
                .when(authorizationService).requireOrganizationMatch(foreign);

        assertThatThrownBy(() -> service.get(notification.getId()))
                .isInstanceOf(AuthorizationException.class);
    }

    @Test
    void getFailsWhenNotificationMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void cancelRejectsNonPendingNotification() {
        UUID id = UUID.randomUUID();
        Notification notification = new Notification();
        notification.setId(id);
        notification.setOrganizationId(UUID.randomUUID());
        notification.setStatus("SENT");
        when(repository.findById(id)).thenReturn(Optional.of(notification));

        assertThatThrownBy(() -> service.cancel(id)).isInstanceOf(ConflictException.class);
    }

    @Test
    void cancelMarksPendingNotificationCancelled() {
        UUID id = UUID.randomUUID();
        Notification notification = new Notification();
        notification.setId(id);
        notification.setOrganizationId(UUID.randomUUID());
        notification.setStatus("PENDING");
        when(repository.findById(id)).thenReturn(Optional.of(notification));
        when(repository.save(any(Notification.class))).thenAnswer(i -> i.getArgument(0));

        var response = service.cancel(id);

        assertThat(response.status()).isEqualTo("CANCELLED");
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }
}

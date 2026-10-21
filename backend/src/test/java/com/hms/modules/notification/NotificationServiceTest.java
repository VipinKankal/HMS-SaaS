package com.hms.modules.notification;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.audit.service.AuditService;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.ConflictException;
import com.hms.common.exception.ResourceNotFoundException;
import com.hms.security.AuthorizationService;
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

    @InjectMocks private NotificationService service;

    private static NotificationRequest directRequest() {
        return new NotificationRequest(null, null, "APPOINTMENT_CREATED", "IN_APP",
                "Title", "Body", null, null, null, null);
    }

    @Test
    void createPersistsPendingNotificationWithServerDerivedTenant() {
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
        verify(auditService).record(any(AuditService.AuditEntry.class));
    }

    @Test
    void createRendersTemplateIntoTitleAndBody() {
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
        when(authorizationService.requireOrganizationId()).thenReturn(organizationId);
        Page<Notification> page = new PageImpl<>(List.of(new Notification()));
        when(repository.search(eq(organizationId), any(), any(), any(Pageable.class))).thenReturn(page);

        var result = service.list(null, null, 0, 10);

        assertThat(result.content()).hasSize(1);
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

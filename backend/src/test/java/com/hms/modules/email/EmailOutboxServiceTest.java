package com.hms.modules.email;

import com.hms.modules.email.service.EmailOutboxService;
import com.hms.modules.email.entity.*;
import com.hms.modules.email.repository.*;
import com.hms.modules.notification.entity.NotificationTemplate;
import com.hms.modules.notification.repository.NotificationTemplateRepository;
import com.hms.security.AuthorizationService;
import com.hms.modules.audit.service.AuditService;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.assertThat;

class EmailOutboxServiceTest {
    private final EmailOutboxRepository outbox = mock(EmailOutboxRepository.class);
    private final EmailDeliveryAttemptRepository attempts = mock(EmailDeliveryAttemptRepository.class);
    private final NotificationTemplateRepository templates = mock(NotificationTemplateRepository.class);
    private final EmailOutboxService service = new EmailOutboxService(outbox, attempts, templates,
            mock(AuthorizationService.class), mock(AuditService.class));

    @Test void preservesMarkupAndEscapesUntrustedValuesOnce() {
        NotificationTemplate t = new NotificationTemplate();
        t.setSubjectTemplate("Hello {{name}}"); t.setBodyTemplate("<p>{{name}}</p>");
        when(templates.findActive("TEST", "EMAIL", null)).thenReturn(Optional.of(t));
        when(outbox.save(any())).thenAnswer(i -> i.getArgument(0));
        var email = service.queueEmail("owner@example.test", "owner", "TEST", Map.of("name", "<x>\"'&"),
                UUID.randomUUID(), "TEST", UUID.randomUUID(), null, null, null);
        assertThat(email.getBody()).isEqualTo("<p>&lt;x&gt;&quot;&#39;&amp;</p>");
        assertThat(email.getSubject()).isEqualTo("Hello <x>\"'&");
        assertThat(email.getStatus()).isEqualTo(EmailOutbox.STATUS_QUEUED);
    }

    @Test void failedThenSuccessfulDeliveryUsesMonotonicAttemptNumbersAndCannotRevertSent() {
        UUID id = UUID.randomUUID(); EmailOutbox e = new EmailOutbox(); e.setId(id);
        when(outbox.findByIdForUpdate(id)).thenReturn(Optional.of(e));
        List<EmailDeliveryAttempt> history = new ArrayList<>();
        when(attempts.findByEmailOutboxIdOrderByAttemptNumberAsc(id)).thenAnswer(i -> List.copyOf(history));
        when(attempts.save(any())).thenAnswer(i -> { EmailDeliveryAttempt a=i.getArgument(0); history.add(a); return a; });
        service.markFailed(id, 99, "SMTP", "failed");
        service.markSent(id, "message", "ok");
        service.markFailed(id, 100, "SMTP", "late failure");
        assertThat(history).extracting(EmailDeliveryAttempt::getAttemptNumber).containsExactly(1,2);
        assertThat(e.getStatus()).isEqualTo(EmailOutbox.STATUS_SENT);
    }

    @Test void registrationAndPasswordSetupRemainSeparateMessages() {
        var queue = mock(EmailOutboxService.class);
        var organizations = mock(com.hms.modules.organization.repository.OrganizationRepository.class);
        UUID organizationId=UUID.randomUUID(), branchId=UUID.randomUUID(), invitationId=UUID.randomUUID();
        when(organizations.findById(organizationId)).thenReturn(Optional.empty());
        var ownerEmails = new com.hms.modules.email.service.OwnerInvitationEmailService(queue, organizations,
                mock(AuthorizationService.class));
        ownerEmails.sendRegistrationConfirmation(organizationId, "owner@example.test", "Owner", "Hospital", "H001");
        ownerEmails.sendOwnerPasswordSetupInvitation(organizationId, branchId, invitationId,
                "owner@example.test", "Owner", "7", null);
        verify(queue).queueEmail(eq("owner@example.test"),eq("Owner"),eq("HOSPITAL_REGISTRATION_SUCCESS"),anyMap(),
                eq(organizationId),eq("HOSPITAL_REGISTRATION"),eq(organizationId),isNull(),isNull(),any());
        verify(queue).queueEmail(eq("owner@example.test"),eq("Owner"),eq("HOSPITAL_OWNER_INVITATION"),
                org.mockito.ArgumentMatchers.argThat(v -> String.valueOf(v.get("inviteUrl")).contains(invitationId.toString())),
                eq(invitationId),eq("OWNER_PASSWORD_SETUP"),eq(organizationId),eq(branchId),isNull(),isNull());
    }
}

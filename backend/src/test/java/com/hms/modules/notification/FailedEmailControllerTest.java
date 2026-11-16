package com.hms.modules.notification;

import com.hms.common.exception.BusinessRuleException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
import com.hms.modules.notification.controller.FailedEmailController;
import com.hms.modules.notification.entity.Notification;
import com.hms.modules.notification.repository.NotificationRepository;
import com.hms.modules.notification.service.NotificationDeliveryStore;
import com.hms.security.AuthorizationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FailedEmailControllerTest {
    @Mock NotificationRepository repository;
    @Mock NotificationDeliveryStore deliveryStore;
    @Mock HospitalOwnerInvitationService invitationService;
    @Mock AuthorizationService authorization;
    @InjectMocks FailedEmailController controller;

    private Notification failedInvitation(UUID id, UUID invitationId) {
        Notification notification = new Notification();
        notification.setId(id);
        notification.setChannel("EMAIL");
        notification.setStatus("FAILED");
        notification.setBody("Invite: __HMS_INVITATION_URL_" + invitationId + "__");
        return notification;
    }

    @Test
    void validInvitationIsQueuedOnce() {
        UUID id = UUID.randomUUID();
        UUID invitationId = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(failedInvitation(id, invitationId)));
        when(invitationService.transientInviteUrl(invitationId)).thenReturn("https://hospital.test/invite");
        when(deliveryStore.requeueFailedEmail(id)).thenReturn(true);

        assertThat(controller.retry(id, null).getBody().data()).isEqualTo(id);
        verify(authorization).requireRole("SUPER_ADMIN");
        verify(invitationService).transientInviteUrl(invitationId);
        verify(deliveryStore).requeueFailedEmail(id);
    }

    @Test
    void expiredOrRevokedInvitationIsNotQueued() {
        UUID id = UUID.randomUUID();
        UUID invitationId = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(failedInvitation(id, invitationId)));
        when(invitationService.transientInviteUrl(invitationId))
                .thenThrow(new BusinessValidationException("INVITATION_NOT_ACTIVE", "Invitation is no longer active"));

        assertThatThrownBy(() -> controller.retry(id, null))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("Invitation is no longer active");
        verify(deliveryStore, never()).requeueFailedEmail(id);
    }

    @Test
    void malformedInvitationMarkerIsNotQueued() {
        UUID id = UUID.randomUUID();
        Notification notification = failedInvitation(id, UUID.randomUUID());
        notification.setBody("Invite: __HMS_INVITATION_URL_invalid__");
        when(repository.findById(id)).thenReturn(Optional.of(notification));

        assertThatThrownBy(() -> controller.retry(id, null)).isInstanceOf(BusinessRuleException.class);
        verify(deliveryStore, never()).requeueFailedEmail(id);
    }

    @Test
    void repeatedRetryCannotQueueAnEmailAgain() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(failedInvitation(id, UUID.randomUUID())));

        assertThatThrownBy(() -> controller.retry(id, null)).isInstanceOf(BusinessRuleException.class);
        verify(deliveryStore).requeueFailedEmail(id);
    }
}

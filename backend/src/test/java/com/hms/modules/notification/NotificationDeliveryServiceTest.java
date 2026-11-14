package com.hms.modules.notification;

import com.hms.modules.notification.service.NotificationDeliveryService.DeliveryOutcome;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hms.modules.notification.entity.Notification;
import com.hms.modules.notification.provider.NotificationProvider;
import com.hms.modules.notification.provider.NotificationProviderRegistry;
import com.hms.modules.notification.service.NotificationDeliveryService;
import com.hms.modules.notification.service.NotificationDeliveryStore;
import com.hms.modules.invitation.service.HospitalOwnerInvitationService;
@ExtendWith(MockitoExtension.class)
class NotificationDeliveryServiceTest {

    @Mock private NotificationDeliveryStore store;
    @Mock private NotificationProviderRegistry registry;
    @Mock private NotificationProvider provider;
    @Mock private HospitalOwnerInvitationService invitationService;
    @org.mockito.Spy private com.hms.modules.auth.service.TenantUrlBuilder tenantUrls =
            new com.hms.modules.auth.service.TenantUrlBuilder("https://{slug}.test/login",
                    "https://{slug}.test/accept?token=__TOKEN__", "test");

    @InjectMocks private NotificationDeliveryService service;

    private static Notification notification(String channel, String recipient) {
        Notification notification = new Notification();
        notification.setId(UUID.randomUUID());
        notification.setChannel(channel);
        notification.setRecipient(recipient);
        notification.setTitle("Title");
        notification.setBody("Body");
        return notification;
    }

    @Test
    void skipsWhenClaimLosesTheRace() {
        UUID id = UUID.randomUUID();
        when(store.claim(id)).thenReturn(false);

        assertThat(service.dispatch(id)).isEqualTo(DeliveryOutcome.SKIPPED);
        verify(store, never()).markSent(any(), any(), any());
        verify(store, never()).markFailed(any(), any(), any());
    }

    @Test
    void sendsThroughResolvedProviderAndFinalizesSuccess() throws Exception {
        UUID id = UUID.randomUUID();
        Notification notification = notification("EMAIL", "a@example.test");
        notification.setId(id);
        when(store.claim(id)).thenReturn(true);
        when(store.load(id)).thenReturn(notification);
        when(registry.resolve("EMAIL")).thenReturn(provider);
        when(provider.name()).thenReturn("smtp");
        when(provider.send(eq("EMAIL"), eq("a@example.test"), any())).thenReturn("msg-1");

        assertThat(service.dispatch(id)).isEqualTo(DeliveryOutcome.SENT);
        verify(store).markSent(id, "smtp", "msg-1");
    }

    @Test
    void requiresRecipientForExternalChannelsAndDoesNotCallProvider() {
        UUID id = UUID.randomUUID();
        when(store.claim(id)).thenReturn(true);
        when(store.load(id)).thenReturn(notification("EMAIL", " "));

        assertThat(service.dispatch(id)).isEqualTo(DeliveryOutcome.FAILED);
        verify(registry, never()).resolve(anyString());
        verify(store).markFailed(eq(id), isNull(), anyString());
    }

    @Test
    void recordsProviderFailureWithoutThrowing() throws Exception {
        UUID id = UUID.randomUUID();
        when(store.claim(id)).thenReturn(true);
        when(store.load(id)).thenReturn(notification("SMS", "+10000000000"));
        when(registry.resolve("SMS")).thenReturn(provider);
        when(provider.name()).thenReturn("twilio");
        when(provider.send(eq("SMS"), anyString(), any())).thenThrow(new IllegalStateException("gateway down"));

        assertThat(service.dispatch(id)).isEqualTo(DeliveryOutcome.FAILED);
        verify(store).markFailed(eq(id), eq("twilio"), anyString());
    }

    @Test
    void inAppChannelDoesNotRequireRecipient() throws Exception {
        UUID id = UUID.randomUUID();
        when(store.claim(id)).thenReturn(true);
        when(store.load(id)).thenReturn(notification("IN_APP", null));
        when(registry.resolve("IN_APP")).thenReturn(provider);
        when(provider.name()).thenReturn("logging");
        when(provider.send(eq("IN_APP"), any(), any())).thenReturn("local-1");

        assertThat(service.dispatch(id)).isEqualTo(DeliveryOutcome.SENT);
        verify(store).markSent(id, "logging", "local-1");
    }

    @Test
    void expandsInvitationLinkOnlyForProviderDelivery() throws Exception {
        UUID id = UUID.randomUUID();
        UUID invitationId = UUID.randomUUID();
        Notification notification = notification("EMAIL", "owner@example.test");
        notification.setBody("Set up account: __HMS_INVITATION_URL_" + invitationId + "__");
        when(store.claim(id)).thenReturn(true);
        when(store.load(id)).thenReturn(notification);
        when(registry.resolve("EMAIL")).thenReturn(provider);
        when(provider.name()).thenReturn("smtp");
        when(invitationService.transientInviteUrl(invitationId)).thenReturn("https://hospital.test/accept?token=secret");
        when(provider.send(eq("EMAIL"), eq("owner@example.test"), any())).thenReturn("msg");

        assertThat(service.dispatch(id)).isEqualTo(DeliveryOutcome.SENT);
        verify(provider).send(eq("EMAIL"), eq("owner@example.test"), org.mockito.ArgumentMatchers.argThat(value ->
                value.body().equals("Set up account: https://hospital.test/accept?token=secret")));
        assertThat(notification.getBody()).contains("__HMS_INVITATION_URL_" + invitationId + "__");
    }

    @Test
    void rejectsMalformedOrMixedInvitationMarkersBeforeSending() throws Exception {
        for (String body : java.util.List.of("__HMS_INVITATION_URL_invalid__",
                "__HMS_INVITATION_URL_" + UUID.randomUUID() + "__ __HMS_INVITATION_URL_" + UUID.randomUUID() + "__")) {
            UUID id = UUID.randomUUID();
            Notification n = notification("EMAIL", "owner@example.test"); n.setBody(body);
            when(store.claim(id)).thenReturn(true); when(store.load(id)).thenReturn(n);
            when(registry.resolve("EMAIL")).thenReturn(provider); when(provider.name()).thenReturn("smtp");
            assertThat(service.dispatch(id)).isEqualTo(DeliveryOutcome.FAILED);
        }
        verify(provider, never()).send(anyString(), anyString(), any());
    }

    @Test
    void escapesInvitationAttributeAndRejectsForeignAuthority() throws Exception {
        UUID invite = UUID.randomUUID();
        for (String url : java.util.List.of("https://hospital.test/accept?token=x&type=owner", "https://evil.invalid/accept")) {
            UUID id = UUID.randomUUID();
            Notification n = notification("EMAIL", "owner@example.test");
            n.setBody("<a href=\"__HMS_INVITATION_URL_" + invite + "__\">Accept</a>");
            when(store.claim(id)).thenReturn(true); when(store.load(id)).thenReturn(n);
            when(registry.resolve("EMAIL")).thenReturn(provider); when(provider.name()).thenReturn("smtp");
            when(invitationService.transientInviteUrl(invite)).thenReturn(url);
            assertThat(service.dispatch(id)).isEqualTo(url.contains("hospital.test") ? DeliveryOutcome.SENT : DeliveryOutcome.FAILED);
        }
        verify(provider).send(eq("EMAIL"), anyString(), org.mockito.ArgumentMatchers.argThat(p -> p.body().contains("&amp;type=owner")));
    }
}

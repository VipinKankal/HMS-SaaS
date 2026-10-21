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
@ExtendWith(MockitoExtension.class)
class NotificationDeliveryServiceTest {

    @Mock private NotificationDeliveryStore store;
    @Mock private NotificationProviderRegistry registry;
    @Mock private NotificationProvider provider;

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
}

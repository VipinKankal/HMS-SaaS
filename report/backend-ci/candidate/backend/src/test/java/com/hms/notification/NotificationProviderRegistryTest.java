package com.hms.modules.notification;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hms.common.exception.ExternalServiceException;
import com.hms.modules.notification.dto.request.NotificationPayload;
import com.hms.modules.notification.provider.NotificationProvider;
import com.hms.modules.notification.provider.NotificationProviderRegistry;
class NotificationProviderRegistryTest {

    private static NotificationProvider provider(Set<String> channels) {
        return new NotificationProvider() {
            @Override public String name() { return "test"; }
            @Override public boolean supports(String channel) {
                return channel != null && channels.contains(channel);
            }
            @Override public String send(String channel, String to, NotificationPayload payload) {
                return "id";
            }
        };
    }

    @Test
    void resolvesChannelCaseInsensitively() {
        NotificationProviderRegistry registry =
                new NotificationProviderRegistry(List.of(provider(Set.of("EMAIL"))));

        assertThat(registry.resolve("email")).isSameAs(registry.resolve("EMAIL"));
        assertThat(registry.supports("Email")).isTrue();
    }

    @Test
    void unsupportedChannelFailsClosed() {
        NotificationProviderRegistry registry =
                new NotificationProviderRegistry(List.of(provider(Set.of("EMAIL"))));

        assertThat(registry.supports("SMS")).isFalse();
        assertThatThrownBy(() -> registry.resolve("SMS"))
                .isInstanceOf(ExternalServiceException.class);
    }

    @Test
    void nullChannelDefaultsToInApp() {
        NotificationProviderRegistry registry =
                new NotificationProviderRegistry(List.of(provider(Set.of("IN_APP"))));

        assertThat(registry.resolve(null).name()).isEqualTo("test");
    }
}

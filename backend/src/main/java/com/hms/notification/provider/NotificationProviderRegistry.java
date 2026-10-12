package com.hms.notification.provider;

import com.hms.common.exception.ExternalServiceException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * Resolves the configured provider for a channel. Configured adapters take precedence over the
 * built-in development provider because Spring orders user beans before this fallback.
 */
@Component
public class NotificationProviderRegistry {

    private final List<NotificationProvider> providers;

    public NotificationProviderRegistry(List<NotificationProvider> providers) {
        this.providers = providers;
    }

    public NotificationProvider resolve(String channel) {
        String normalized = channel == null ? "IN_APP" : channel.toUpperCase(Locale.ROOT);
        return providers.stream()
                .filter(provider -> provider.supports(normalized))
                .findFirst()
                .orElseThrow(() -> new ExternalServiceException("NOTIFICATION_CHANNEL_UNSUPPORTED",
                        "No notification provider supports channel " + normalized));
    }

    public boolean supports(String channel) {
        String normalized = channel == null ? "IN_APP" : channel.toUpperCase(Locale.ROOT);
        return providers.stream().anyMatch(provider -> provider.supports(normalized));
    }
}

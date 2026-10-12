package com.hms.notification;

import com.hms.notification.provider.LoggingNotificationProvider;
import com.hms.notification.provider.HttpNotificationProvider;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class NotificationExternalDeliveryTest {
    @Test void unconfiguredExternalChannelsNeverReportSuccessfulDelivery() {
        var provider = new LoggingNotificationProvider();
        assertThat(provider.supports("EMAIL")).isFalse();
        assertThat(provider.supports("SMS")).isFalse();
        assertThat(provider.supports("IN_APP")).isTrue();
        assertThatThrownBy(() -> provider.send("EMAIL", "patient@example.test", new NotificationPayload("Title", "Body", java.util.Map.of())))
                .isInstanceOf(com.hms.common.exception.ExternalServiceException.class);
    }
    @Test void gatewayRejectsInsecureOrMissingConfiguration() {
        assertThatThrownBy(() -> new HttpNotificationProvider("http://example.test/send", "secret"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HttpNotificationProvider("https://example.test/send", ""))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

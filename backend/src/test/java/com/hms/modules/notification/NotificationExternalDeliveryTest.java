package com.hms.modules.notification;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import static org.assertj.core.api.Assertions.*;

import java.net.http.HttpClient;
import java.util.Map;
import java.util.Objects;

import com.hms.modules.notification.dto.request.NotificationPayload;
import com.hms.modules.notification.provider.HttpNotificationProvider;
import com.hms.modules.notification.provider.LoggingNotificationProvider;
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

    @Test void gatewayReleasesHttpClientWhenApplicationContextCloses() {
        HttpClient httpClient;
        try (var context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource(
                    "gatewayTest", Map.of("hms.notification.gateway.enabled", true)));
            context.registerBean(HttpNotificationProvider.class,
                    () -> new HttpNotificationProvider("https://example.test/send", "secret"));
            context.refresh();
            var provider = context.getBean(HttpNotificationProvider.class);
            httpClient = (HttpClient) Objects.requireNonNull(
                    ReflectionTestUtils.getField(provider, "httpClient"), "Provider HTTP client must not be null");
            assertThat(httpClient).isNotNull();
            assertThat(httpClient.isTerminated()).isFalse();
        }
        assertThat(httpClient.isTerminated()).isTrue();
    }
}

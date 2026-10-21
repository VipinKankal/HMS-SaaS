package com.hms.modules.notification.provider;

import jakarta.annotation.PreDestroy;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Set;

import com.hms.modules.notification.dto.request.NotificationPayload;
/** Adapter contract: POST JSON to a secured notification gateway; response must contain messageId. */
@Component
@ConditionalOnProperty(name = "hms.notification.gateway.enabled", havingValue = "true")
public class HttpNotificationProvider implements NotificationProvider {
    private final HttpClient httpClient;
    private final RestClient client;
    private final String endpoint;

    public HttpNotificationProvider(
            @Value("${hms.notification.gateway.url:}") String endpoint,
            @Value("${hms.notification.gateway.token:}") String token) {
        URI uri = URI.create(endpoint);
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                || token.isBlank()) throw new IllegalArgumentException("Notification gateway requires HTTPS and an access token");
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var factory = new org.springframework.http.client.JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.client = RestClient.builder().requestFactory(factory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token).build();
        this.endpoint = endpoint;
    }

    @PreDestroy
    public void close() {
        httpClient.close();
    }

    @Override public String name() { return "http-gateway"; }
    @Override public boolean supports(String channel) {
        return channel != null && Set.of("EMAIL", "SMS", "PUSH").contains(channel.toUpperCase(java.util.Locale.ROOT));
    }
    @Override public String send(String channel, String to, NotificationPayload payload) {
        if (!supports(channel)) throw new IllegalArgumentException("Unsupported notification channel");
        GatewayResponse response = client.post().uri(endpoint)
                .body(new GatewayRequest(channel, to, payload.title(), payload.body(), payload.data()))
                .retrieve().body(GatewayResponse.class);
        if (response == null || response.messageId() == null || response.messageId().isBlank()) {
            throw new IllegalStateException("Notification gateway did not acknowledge delivery");
        }
        return response.messageId();
    }
    record GatewayRequest(String channel, String recipient, String title, String body, java.util.Map<String, Object> data) { }
    record GatewayResponse(String messageId) { }
}

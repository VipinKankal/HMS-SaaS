package com.hms.modules.dicom.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import com.hms.modules.dicom.PacsClient;
import com.hms.modules.dicom.service.HttpPacsClient;
/**
 * Wires the PACS adapter. The {@link PacsClient} bean is always present so the application context
 * starts in every environment; an unconfigured adapter fails closed at call time (§33, §59).
 */
@Configuration
public class PacsClientConfiguration {

    @Bean
    public PacsClient pacsClient(PacsProperties properties) {
        return new HttpPacsClient(buildRestClient(properties), properties);
    }

    static RestClient buildRestClient(PacsProperties properties) {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(properties.isConfigured() ? properties.getBaseUrl() : "http://localhost:0");
        return configureBuilder(builder, properties).build();
    }

    public static RestClient.Builder configureBuilder(RestClient.Builder builder, PacsProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeoutMs());
        requestFactory.setReadTimeout(properties.getReadTimeoutMs());
        return builder
                .requestFactory(requestFactory)
                .defaultHeaders(headers -> applyAuthentication(headers, properties));
    }

    private static void applyAuthentication(HttpHeaders headers, PacsProperties properties) {
        if (properties.getAuthToken() != null && !properties.getAuthToken().isBlank()) {
            headers.setBearerAuth(properties.getAuthToken());
        } else if (properties.getUsername() != null && !properties.getUsername().isBlank()) {
            headers.setBasicAuth(properties.getUsername(), properties.getPassword());
        }
    }
}

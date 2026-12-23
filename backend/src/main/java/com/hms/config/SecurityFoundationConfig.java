package com.hms.config;

import org.springframework.http.HttpStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.hms.common.response.ApiErrorResponseWriter;
import com.hms.security.HmsJwtAuthenticationConverter;
import com.hms.modules.auth.service.TenantHostResolver;
@Configuration
@EnableMethodSecurity
public class SecurityFoundationConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    SecurityFilterChain foundationSecurityFilterChain(
            HttpSecurity http,
            ApiErrorResponseWriter errorResponseWriter,
            HmsJwtAuthenticationConverter jwtAuthenticationConverter,
            TenantHostResolver tenantHostResolver) throws Exception {
        http.authorizeHttpRequests(authorize -> authorize
                .requestMatchers(
                        "/actuator/health",
                        "/actuator/health/**",
                        "/api/v1/auth/login",
                        "/api/v1/auth/tenant-context",
                        "/api/v1/auth/refresh",
                        "/api/v1/auth/session-access",
                        "/api/v1/auth/logout",
                        "/api/v1/auth/hospital/session-recovery/logout",
                        "/api/v1/auth/hospital/session-recovery-v2/*/logout",
                        "/api/v1/auth/forgot-password",
                        "/api/v1/auth/verify-reset-otp",
                        "/api/v1/auth/reset-password",
                        "/api/v1/auth/email-change/verify",
                        "/api/v1/invitations/validate",
                        "/api/v1/invitations/accept",
                        "/api/v1/staff/invitations/validate",
                        "/api/v1/staff/invitations/accept",
                        "/api/v1/portal/auth/login",
                        "/api/v1/portal/auth/refresh",
                        "/api/v1/portal/**",
                        "/api/v1/webhooks/**"
                ).permitAll()
                .anyRequest().authenticated());
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        http.cors(org.springframework.security.config.Customizer.withDefaults());
        http.headers(headers -> headers
                .addHeaderWriter(new org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter(
                        request -> request.getRequestURI().startsWith("/api/"),
                        new org.springframework.security.web.header.writers.StaticHeadersWriter(
                                "Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'")))
                .referrerPolicy(policy -> policy.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)));
        http.addFilterAfter(new com.hms.security.tenant.TenantContextFilter(tenantHostResolver),
                org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter.class);
        http.exceptionHandling(errors -> errors
                .authenticationEntryPoint((request, response, exception) -> errorResponseWriter.write(
                        request, response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication is required"))
                .accessDeniedHandler((request, response, exception) -> errorResponseWriter.write(
                        request, response, HttpStatus.FORBIDDEN, "FORBIDDEN", "Access is denied")));
        http.oauth2ResourceServer(oauth2 -> oauth2
                .bearerTokenResolver(request -> {
                    // Portal controllers authenticate their own opaque sessions.
                    // The staff JWT filter must not reject these as malformed JWTs.
                    String path = request.getRequestURI().substring(request.getContextPath().length());
                    if (path.startsWith("/api/v1/portal/")) return null;
                    // Logout is intentionally refresh-cookie + CSRF based, so an expired
                    // access JWT must not prevent the controller from revoking that session.
                    if (path.equals("/api/v1/auth/logout")) return null;
                    return new org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver()
                            .resolve(request);
                })
                .authenticationEntryPoint((request, response, exception) -> errorResponseWriter.write(
                        request, response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication is required"))
                .accessDeniedHandler((request, response, exception) -> errorResponseWriter.write(
                        request, response, HttpStatus.FORBIDDEN, "FORBIDDEN", "Access is denied"))
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));
        // APIs authenticate with explicit Authorization bearer headers, not browser cookies.
        http.csrf(csrf -> csrf.disable());
        return http.build();
    }

    @Bean
    org.springframework.web.cors.CorsConfigurationSource corsConfigurationSource(
            @org.springframework.beans.factory.annotation.Value("${hms.security.cors.allowed-origins:}") String origins) {
        var configuration = new org.springframework.web.cors.CorsConfiguration();
        var allowed = java.util.Arrays.stream(origins.split(",")).map(value -> value.trim()).filter(value -> !value.isEmpty()).toList();
        // Security: if no origins configured, use a default secure origin for development
        // Production MUST set HMS_SECURITY_CORS_ALLOWED_ORIGINS to restrict origins
        if (allowed.isEmpty()) {
            allowed = java.util.List.of("http://localhost:3039", "http://127.0.0.1:3039", "http://localhost:5173", "http://127.0.0.1:5173");
        }
        for (String origin : allowed) {
            java.net.URI uri = java.net.URI.create(origin);
            if (origin.contains("*") || uri.getHost() == null || uri.getUserInfo() != null
                    || !("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                    || uri.getQuery() != null || uri.getFragment() != null || !uri.getPath().isEmpty()) {
                throw new IllegalArgumentException("CORS origins must be exact HTTP(S) origins");
            }
        }
        configuration.setAllowedOrigins(allowed);
        configuration.setAllowedMethods(java.util.List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(java.util.List.of("Authorization", "Content-Type", "X-Request-Id",
                "X-CSRF-Token", "X-HMS-Refresh-Protocol", "X-HMS-Refresh-Session-Id",
                "X-HMS-Refresh-Migration", "Idempotency-Key"));
        configuration.setExposedHeaders(java.util.List.of("X-Request-Id", "X-HMS-Refresh-Session-Id", "Retry-After"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(600L);
        var source = new org.springframework.web.cors.UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}

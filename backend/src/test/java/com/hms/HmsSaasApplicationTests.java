package com.hms;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.oauth2.jwt.Jwt;
import java.util.Set;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

import com.hms.common.exception.InvalidStateTransitionException;
import com.hms.modules.ipd.service.FacilitySetupService;
import com.hms.security.AuthenticatedUser;
import com.hms.security.JwtAccessTokenClaims;
import com.hms.security.JwtAccessTokenService;
import com.hms.security.JwtIdentityService;
import com.hms.modules.user.service.UserService;
import com.hms.testing.RepositoryMockRegistrar;
@SpringBootTest(properties = {
        "hms.security.cors.allowed-origins=https://portal.example.test",
        "hms.bootstrap.super-admin.enabled=false"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({HmsSaasApplicationTests.ProtectedTestEndpoint.class, RepositoryMockRegistrar.class})
class HmsSaasApplicationTests {

    // This database-free suite verifies HTTP/security envelopes. Real identity
    // validation and revocation are covered by PostgreSQL integration tests.
    @MockitoBean
    JwtIdentityService identities;

    @MockitoBean
    UserService userService;

    @MockitoBean
    FacilitySetupService facilitySetupService;

    @MockitoBean
    com.hms.modules.auth.service.TenantHostResolver tenantHosts;

    @MockitoBean
    org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @BeforeEach
    void stubIdentityForTransportTests() {
        UUID organizationId = UUID.randomUUID();
        org.mockito.Mockito.when(tenantHosts.classify(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(new com.hms.modules.auth.service.TenantHostResolver.HostResolution(
                        com.hms.modules.auth.service.TenantHostResolver.HostType.TENANT,
                        "transport.example.test", organizationId));
        org.mockito.Mockito.when(identities.authenticate(org.mockito.ArgumentMatchers.any(Jwt.class)))
                .thenAnswer(invocation -> new AuthenticatedUser(UUID.randomUUID(), organizationId,
                        UUID.randomUUID(), Set.of("DOCTOR"), Set.of(), 1));
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtAccessTokenService jwtAccessTokenService;

    @Autowired
    private KeyPair jwtSigningKeyPair;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void applicationContextStarts() {
        // Successful test setup verifies that the application context starts.
    }

    @Test
    void applicationProvidesObjectMapperForRequestFilters() {
        assertThat(objectMapper).isNotNull();
    }

    @Test
    void healthEndpointReportsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void applicationRoutesRemainProtectedWithoutAuthentication() throws Exception {
        String requestId = UUID.randomUUID().toString();
        mockMvc.perform(get("/test/security/protected").header("X-Request-Id", requestId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void authenticationFailuresUseTheStandardErrorEnvelopeAndRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();

        mockMvc.perform(get("/test/security/protected").header("X-Request-Id", requestId))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Request-Id", requestId))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.error.details").isArray())
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void authorizationFailuresUseTheStandardErrorEnvelopeAndRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        String token = jwtAccessTokenService.createAccessToken(new JwtAccessTokenClaims(
                "test-user", "test-user", "test-organization", "test-branch", List.of("DOCTOR"), 1));

        mockMvc.perform(get("/test/security/forbidden")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Request-Id", requestId))
                .andExpect(status().isForbidden())
                .andExpect(header().string("X-Request-Id", requestId))
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void requestValidationErrorsUseTheStandardErrorEnvelopeWithoutEchoingValues() throws Exception {
        String requestId = UUID.randomUUID().toString();
        String token = jwtAccessTokenService.createAccessToken(new JwtAccessTokenClaims(
                "test-user", "test-user", "test-organization", "test-branch", List.of("DOCTOR"), 1));

        mockMvc.perform(post("/test/validation")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Request-Id", requestId)
                        .contentType("application/json")
                        .content("{\"name\":\"too-long\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("X-Request-Id", requestId))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0]").value("name: size must be between 0 and 3"))
                .andExpect(jsonPath("$.requestId").value(requestId))
                .andExpect(result -> org.assertj.core.api.Assertions.assertThat(
                        result.getResponse().getContentAsString()).doesNotContain("too-long"));
    }

    @Test
    void malformedJsonUsesTheStandardErrorEnvelopeAndRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        String token = jwtAccessTokenService.createAccessToken(new JwtAccessTokenClaims(
                "test-user", "test-user", "test-organization", "test-branch", List.of("DOCTOR"), 1));

        mockMvc.perform(post("/test/validation")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Request-Id", requestId)
                        .contentType("application/json")
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("X-Request-Id", requestId))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void missingResourcesUseTheStandardNotFoundEnvelopeAndRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        String token = jwtAccessTokenService.createAccessToken(new JwtAccessTokenClaims(
                "test-user", "test-user", "test-organization", "test-branch", List.of("DOCTOR"), 1));

        mockMvc.perform(get("/api/v1/__test_missing_resource")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Request-Id", requestId))
                .andExpect(status().isNotFound())
                .andExpect(header().string("X-Request-Id", requestId))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void invalidStateTransitionsUseConflictEnvelopeAndRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        String token = jwtAccessTokenService.createAccessToken(new JwtAccessTokenClaims(
                "test-user", "test-user", "test-organization", "test-branch", List.of("SUPER_ADMIN"), 1));

        mockMvc.perform(get("/test/state-transition")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Request-Id", requestId))
                .andExpect(status().isConflict())
                .andExpect(header().string("X-Request-Id", requestId))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("INVALID_STATE_TRANSITION"))
                .andExpect(jsonPath("$.requestId").value(requestId));
    }

    @Test
    void applicationRoutesRejectMalformedBearerTokens() throws Exception {
        mockMvc.perform(get("/test/security/protected")
                        .header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validRs256AccessTokenReachesProtectedTestHandler() throws Exception {
        String token = jwtAccessTokenService.createAccessToken(new JwtAccessTokenClaims(
                "test-user", "test-user", "test-organization", "test-branch", List.of("DOCTOR"), 1));

        mockMvc.perform(get("/test/security/protected")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string("protected-test-handler"));
    }

    @Test
    void expiredRs256AccessTokenIsRejectedBySecurityFilter() throws Exception {
        String token = signedToken(jwtSigningKeyPair, Instant.now().minusSeconds(120),
                Instant.now().minusSeconds(60));

        mockMvc.perform(get("/test/security/protected")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidSignatureRs256AccessTokenIsRejectedBySecurityFilter() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        String token = signedToken(generator.generateKeyPair(), Instant.now().minusSeconds(5),
                Instant.now().plusSeconds(60));

        mockMvc.perform(get("/test/security/protected")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void missingRequestIdGeneratesUuidV4AndClearsMdcAfterRequest() throws Exception {
        String effectiveRequestId = mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getHeader("X-Request-Id");

        assertThat(effectiveRequestId).isNotNull();
        assertThat(UUID.fromString(effectiveRequestId).version()).isEqualTo(4);
        assertThat(MDC.get("requestId")).isNull();
    }

    @Test
    void validCanonicalRequestIdIsPropagated() throws Exception {
        String requestId = UUID.randomUUID().toString();

        mockMvc.perform(get("/actuator/health").header("X-Request-Id", requestId))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", requestId));
    }

    @Test
    void invalidRequestIdIsRejectedWithoutEchoingClientValue() throws Exception {
        mockMvc.perform(get("/actuator/health").header("X-Request-Id", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST_ID"))
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(result -> {
                    String effectiveRequestId = result.getResponse().getHeader("X-Request-Id");
                    assertThat(result.getResponse().getContentAsString())
                            .contains("\"requestId\":\"" + effectiveRequestId + "\"")
                            .doesNotContain("not-a-uuid");
                });
    }

    @Test
    void oversizedRequestIdIsRejected() throws Exception {
        String oversizedRequestId = UUID.randomUUID() + "x";

        mockMvc.perform(get("/actuator/health").header("X-Request-Id", oversizedRequestId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST_ID"));
    }

    @Test
    void mdcIsClearedAfterInvalidRequestIdShortCircuit() throws Exception {
        mockMvc.perform(get("/actuator/health").header("X-Request-Id", "not-a-uuid"))
                .andExpect(status().isBadRequest());

        assertThat(MDC.get("requestId")).isNull();
    }

    @Test
    void errorResponseUsesEffectiveRequestId() throws Exception {
        String requestId = UUID.randomUUID().toString();
        String token = jwtAccessTokenService.createAccessToken(new JwtAccessTokenClaims(
                "test-user", "test-user", "test-organization", "test-branch", List.of("DOCTOR"), 1));

        mockMvc.perform(get("/test/request-id/error")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Request-Id", requestId))
                .andExpect(status().isInternalServerError())
                .andExpect(header().string("X-Request-Id", requestId))
                .andExpect(jsonPath("$.requestId").value(requestId))
                .andExpect(jsonPath("$.error.code").value("INTERNAL_SERVER_ERROR"));
    }

    private static String signedToken(KeyPair keyPair, Instant issuedAt, Instant expiresAt) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("test-user")
                .issueTime(Date.from(issuedAt))
                .expirationTime(Date.from(expiresAt))
                .jwtID(UUID.randomUUID().toString())
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        jwt.sign(new RSASSASigner((RSAPrivateKey) keyPair.getPrivate()));
        return jwt.serialize();
    }

    @Test
    void corsAllowsOnlyConfiguredOriginsAndExplicitBearerHeaders() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/api/v1/me")
                        .header("Origin", "https://portal.example.test")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization,X-Request-Id"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "https://portal.example.test"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/api/v1/me")
                        .header("Origin", "https://untrusted.example.test").header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void databaseConflictsAreSafeAndApiSecurityHeadersArePresent() throws Exception {
        String token = jwtAccessTokenService.createAccessToken(new JwtAccessTokenClaims(
                "test-user", "test-user", "test-organization", "test-branch", List.of("DOCTOR"), 1));
        for (String kind : List.of("integrity", "concurrent")) {
            mockMvc.perform(get("/api/v1/__test/errors").param("kind", kind).header("Authorization", "Bearer " + token))
                    .andExpect(status().isConflict())
                    .andExpect(header().string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(header().string("Referrer-Policy", "no-referrer"))
                    .andExpect(result -> assertThat(result.getResponse().getContentAsString()).doesNotContain("private-database-value", "SQL"));
        }
        mockMvc.perform(get("/api/v1/__test/errors").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("error.code").value("VALIDATION_ERROR"));
    }

    @RestController
    static class ProtectedTestEndpoint {

        @GetMapping("/api/v1/__test/errors")
        String databaseError(@org.springframework.web.bind.annotation.RequestParam String kind) {
            if ("integrity".equals(kind)) throw new org.springframework.dao.DataIntegrityViolationException("SQL private-database-value");
            throw new org.springframework.dao.OptimisticLockingFailureException("private-database-value");
        }

        @GetMapping("/test/security/protected")
        String protectedEndpoint() {
            return "protected-test-handler";
        }

        @PreAuthorize("denyAll()")
        @GetMapping("/test/security/forbidden")
        String forbiddenEndpoint() {
            return "unreachable";
        }

        @GetMapping("/test/request-id/error")
        String requestIdErrorEndpoint() {
            throw new IllegalStateException("test exception");
        }

        @GetMapping("/test/state-transition")
        String invalidStateTransitionEndpoint() {
            throw new InvalidStateTransitionException("test exception");
        }

        @PostMapping("/test/validation")
        String validationEndpoint(@Valid @RequestBody ValidationProbe request) {
            return request.name();
        }

        record ValidationProbe(@NotBlank @Size(max = 3) String name) { }
    }
}


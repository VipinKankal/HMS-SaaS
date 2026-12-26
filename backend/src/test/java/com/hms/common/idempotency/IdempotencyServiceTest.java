package com.hms.common.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.security.AuthenticatedUser;
import com.hms.security.AuthorizationService;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class IdempotencyServiceTest {

    @Test
    void equivalentRequestsWithDifferentFieldOrderReuseTheSameResult() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ObjectMapper mapper = new ObjectMapper();
        AuthorizationService authorization = mock(AuthorizationService.class);
        doNothing().when(authorization).requirePermission("PATIENT_PAYMENT_CREATE");
        mockTenantIdentity(authorization, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());

        IdempotencyService service = new IdempotencyService(jdbc, mapper, authorization);

        Map<String, Object> firstRequest = new LinkedHashMap<>();
        firstRequest.put("b", 2);
        firstRequest.put("a", 1);

        Map<String, Object> secondRequest = new LinkedHashMap<>();
        secondRequest.put("a", 1);
        secondRequest.put("b", 2);

        String requestHash = invokeHash(service, mapper.writeValueAsString(firstRequest));
        AtomicInteger queryCount = new AtomicInteger();
        when(jdbc.queryForObject(
                eq("SELECT count(*) FROM pg_advisory_xact_lock(hashtextextended(?, 0))"),
                eq(Long.class),
                any(Object[].class)))
                .thenReturn(0L);
        when(jdbc.queryForList(
                eq("SELECT request_hash, response_body FROM idempotency_records WHERE scope=? AND request_key=?"),
                any(Object[].class)))
                .thenAnswer(invocation -> {
                    if (queryCount.getAndIncrement() == 0) {
                        return Collections.emptyList();
                    }
                    return List.of(Map.of("request_hash", requestHash, "response_body", "\"stored-result\""));
                });

        String firstResponse = service.execute("same-key", "TEST_OP", "PATIENT_PAYMENT_CREATE", firstRequest,
                String.class, () -> "first-result");
        String secondResponse = service.execute("same-key", "TEST_OP", "PATIENT_PAYMENT_CREATE", secondRequest,
                String.class, () -> "should-not-run");

        assertThat(firstResponse).isEqualTo("first-result");
        assertThat(secondResponse).isEqualTo("stored-result");
    }

    @Test
    void directRefundReplayRunsAuthorizationAndSkipsExecution() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ObjectMapper mapper = new ObjectMapper();
        AuthorizationService authorization = mock(AuthorizationService.class);
        mockTenantIdentity(authorization, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        IdempotencyService service = new IdempotencyService(jdbc, mapper, authorization);
        Map<String, Object> request = Map.of("paymentId", "payment-1");
        String requestHash = invokeHash(service, mapper.writeValueAsString(request));
        when(jdbc.queryForObject(
                eq("SELECT count(*) FROM pg_advisory_xact_lock(hashtextextended(?, 0))"),
                eq(Long.class),
                any(Object[].class)))
                .thenReturn(0L);
        when(jdbc.queryForList(
                eq("SELECT request_hash, response_body FROM idempotency_records WHERE scope=? AND request_key=?"),
                any(Object[].class)))
                .thenReturn(List.of(Map.of("request_hash", requestHash, "response_body", "\"stored-result\"")));
        AtomicInteger authorizationChecks = new AtomicInteger();
        AtomicInteger actions = new AtomicInteger();

        String response = service.executeWithAuthorization(
                "replay-key", "DIRECT_REFUND", request, String.class, authorizationChecks::incrementAndGet,
                () -> {
                    actions.incrementAndGet();
                    return "new-result";
                });

        assertThat(response).isEqualTo("stored-result");
        assertThat(authorizationChecks).hasValue(1);
        assertThat(actions).hasValue(0);
    }

    @Test
    void reusedDirectRefundKeyRejectsDifferentRefundDetails() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ObjectMapper mapper = new ObjectMapper();
        AuthorizationService authorization = mock(AuthorizationService.class);
        mockTenantIdentity(authorization, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        IdempotencyService service = new IdempotencyService(jdbc, mapper, authorization);
        Map<String, Object> originalRequest = Map.of("paymentId", "payment-1", "amount", 10);
        String originalHash = invokeHash(service, mapper.writeValueAsString(originalRequest));
        when(jdbc.queryForObject(
                eq("SELECT count(*) FROM pg_advisory_xact_lock(hashtextextended(?, 0))"),
                eq(Long.class),
                any(Object[].class)))
                .thenReturn(0L);
        when(jdbc.queryForList(
                eq("SELECT request_hash, response_body FROM idempotency_records WHERE scope=? AND request_key=?"),
                any(Object[].class)))
                .thenReturn(List.of(Map.of("request_hash", originalHash, "response_body", "\"stored-result\"")));

        assertThatThrownBy(() -> service.executeWithAuthorization(
                "same-refund-key", "DIRECT_REFUND",
                Map.of("paymentId", "payment-1", "amount", 20),
                String.class, () -> { }, () -> "must-not-run"))
                .isInstanceOf(com.hms.common.exception.ConflictException.class)
                .hasMessageContaining("different request");
    }

    private String invokeHash(IdempotencyService service, String json) throws Exception {
        Method method = IdempotencyService.class.getDeclaredMethod("hash", String.class);
        method.setAccessible(true);
        return (String) method.invoke(service, json);
    }

    private static void mockTenantIdentity(
            AuthorizationService authorization, UUID organizationId, UUID branchId, UUID userId) {
        when(authorization.requireOrganizationId()).thenReturn(organizationId);
        when(authorization.currentUserId()).thenReturn(userId);
        when(authorization.currentUser()).thenReturn(new AuthenticatedUser(
                userId, organizationId, branchId, Set.of(), Set.of(), 0));
    }
}

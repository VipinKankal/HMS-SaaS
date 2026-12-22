package com.hms.common.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.hamcrest.Matchers.matchesPattern;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hms.common.response.ApiErrorResponseWriter;
class RateLimitInterceptorTest {

    private static final int AUTH_LIMIT = 20;
    private static final int TENANT_CONTEXT_LIMIT = 30;
    private static final int RECOVERY_LOGOUT_LIMIT = 30;

    private final MutableClock clock = new MutableClock(1_700_000_000_000L);

    private RateLimitProperties props;
    private MockMvc mockMvc;

    @RestController
    static class SensitiveController {

        @PostMapping("/api/v1/auth/login")
        public String login() {
            return "ok";
        }

        @GetMapping("/api/v1/auth/tenant-context")
        public String tenantContext() {
            return "tenant";
        }

        @PostMapping("/api/v1/auth/hospital/session-recovery-v2/{sessionId}/logout")
        public String recoveryLogout(@PathVariable String sessionId) {
            return "logout:" + sessionId;
        }

        @PostMapping("/api/v1/auth/hospital/session-recovery/logout")
        public String legacyRecoveryLogout() {
            return "legacy-logout";
        }

        @PostMapping("/api/v1/users/{userId}/reset-password")
        public String reset(@PathVariable String userId) {
            return "reset:" + userId;
        }
    }

    @BeforeEach
    void setUp() {
        props = new RateLimitProperties();
        props.setEnabled(true);
        props.setRoutes(new ArrayList<>());
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        RateLimitInterceptor interceptor = new RateLimitInterceptor(props,
                new InMemoryRateLimiter(clock), new ApiErrorResponseWriter(objectMapper));
        mockMvc = MockMvcBuilders.standaloneSetup(new SensitiveController())
                .addInterceptors(interceptor)
                .build();
    }

    @Test
    void sensitiveEndpointAllowsRequestsUpToLimit() throws Exception {
        for (int i = 0; i < AUTH_LIMIT; i++) {
            mockMvc.perform(post("/api/v1/auth/login")).andExpect(status().isOk());
        }
    }

    @Test
    void sensitiveEndpointReturns429BeyondLimitWithRetryAfter() throws Exception {
        for (int i = 0; i < AUTH_LIMIT; i++) {
            mockMvc.perform(post("/api/v1/auth/login")).andExpect(status().isOk());
        }
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", matchesPattern("[0-9]+")))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("RATE_LIMIT_EXCEEDED"))
                .andReturn();

        int retryAfter = Integer.parseInt(result.getResponse().getHeader("Retry-After"));
        assertTrue(retryAfter > 0 && retryAfter <= 60);
    }

    @Test
    void differentSensitiveRoutesAreCountedIndependently() throws Exception {
        for (int i = 0; i < AUTH_LIMIT + 1; i++) {
            mockMvc.perform(post("/api/v1/auth/login"));
        }
        mockMvc.perform(post("/api/v1/users/u1/reset-password"))
                .andExpect(status().isOk());
    }

    @Test
    void tenantContextAndRecoveryLogoutHaveIndependentBoundedLimits() throws Exception {
        for (int i = 0; i < TENANT_CONTEXT_LIMIT; i++) {
            mockMvc.perform(get("/api/v1/auth/tenant-context")).andExpect(status().isOk());
        }
        for (int i = 0; i < RECOVERY_LOGOUT_LIMIT; i++) {
            mockMvc.perform(post("/api/v1/auth/hospital/session-recovery-v2/session-" + i + "/logout"))
                    .andExpect(status().isOk());
        }
        for (int i = 0; i < AUTH_LIMIT; i++) {
            mockMvc.perform(post("/api/v1/auth/login")).andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/v1/auth/tenant-context"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "40"));
        mockMvc.perform(post("/api/v1/auth/hospital/session-recovery-v2/session-over-limit/logout"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "40"));
        for (int i = 0; i < RECOVERY_LOGOUT_LIMIT; i++) {
            mockMvc.perform(post("/api/v1/auth/hospital/session-recovery/logout"))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/v1/auth/hospital/session-recovery/logout"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "40"));
        mockMvc.perform(post("/api/v1/auth/login")).andExpect(status().isTooManyRequests());
    }

    @Test
    void disabledModePassesThrough() throws Exception {
        props.setEnabled(false);
        for (int i = 0; i < AUTH_LIMIT + 5; i++) {
            mockMvc.perform(post("/api/v1/auth/login")).andExpect(status().isOk());
        }
    }

    @Test
    void changingForwardedForCannotBypassClientLimit() throws Exception {
        for (int i = 0; i < AUTH_LIMIT + 1; i++) {
            mockMvc.perform(post("/api/v1/auth/login").header("X-Forwarded-For", "1.2.3.4"));
        }
        mockMvc.perform(post("/api/v1/auth/login").header("X-Forwarded-For", "9.9.9.9"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void differentRemoteAddressesHaveIndependentLimits() throws Exception {
        for (int i = 0; i < AUTH_LIMIT; i++) {
            mockMvc.perform(post("/api/v1/auth/login").with(request -> {
                request.setRemoteAddr("192.0.2.1");
                return request;
            })).andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/v1/auth/login").with(request -> {
            request.setRemoteAddr("192.0.2.2");
            return request;
        })).andExpect(status().isOk());
    }

    @Test
    void concurrentBoundaryNeverAllowsMoreThanConfiguredLimit() throws Exception {
        var limiter = new InMemoryRateLimiter(clock);
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Future<RateLimitResult>> results = new ArrayList<>();
            for (int i = 0; i < AUTH_LIMIT + 10; i++) {
                results.add(executor.submit(() -> limiter.tryAcquire("concurrent|login", AUTH_LIMIT, 60)));
            }
            long allowed = 0;
            for (Future<RateLimitResult> result : results) {
                if (result.get().allowed()) allowed++;
            }
            assertTrue(allowed <= AUTH_LIMIT);
        } finally {
            executor.shutdownNow();
        }
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(long epochMillis) {
            this.instant = Instant.ofEpochMilli(epochMillis);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}

package com.hms.common.redis;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hms.common.ratelimit.RateLimitResult;
class RedisRateLimiterTest {

    private static final String PREFIX = "hms:ratelimit:";

    private record Store(Map<String, Long> counts, Map<String, Long> expiresAtNanos,
                         AtomicLong nowSeconds) {
    }

    private static FakeRedisServer server(final Store store) throws Exception {
        return new FakeRedisServer(command -> {
            String key = "EVAL".equals(command.name()) ? command.args().get(2) : command.args().get(0);
            switch (command.name()) {
                case "EVAL" -> {
                    expireIfDue(store, key);
                    long count = store.counts().merge(key, 1L, (left, right) -> Long.sum(left, right));
                    long window = Long.parseLong(command.args().get(4));
                    store.expiresAtNanos().putIfAbsent(key, (store.nowSeconds().get() + window) * 1_000L);
                    long ttl = Math.max(1, store.expiresAtNanos().get(key) / 1_000L - store.nowSeconds().get());
                    return ":" + (count > Long.parseLong(command.args().get(3)) ? ttl : 0) + "\r\n";
                }
                case "INCR" -> {
                    expireIfDue(store, key);
                    long count = store.counts().merge(key, 1L, (left, right) -> Long.sum(left, right));
                    return ":" + count;
                }
                case "EXPIRE" -> {
                    store.expiresAtNanos().put(key, (store.nowSeconds().get()
                            + Long.parseLong(command.args().get(1))) * 1_000L);
                    return ":1";
                }
                case "TTL" -> {
                    expireIfDue(store, key);
                    Long deadline = store.expiresAtNanos().get(key);
                    if (deadline == null) {
                        return ":-1";
                    }
                    long ttlSeconds = Math.max(0, (deadline - store.nowSeconds().get() * 1_000L) / 1_000L);
                    return ":" + ttlSeconds;
                }
                default -> {
                    return "-ERR unknown command " + command.name();
                }
            }
        });
    }

    private static void expireIfDue(Store store, String key) {
        Long deadline = store.expiresAtNanos().get(key);
        if (deadline != null && deadline <= store.nowSeconds().get() * 1_000L) {
            store.counts().remove(key);
            store.expiresAtNanos().remove(key);
        }
    }

    private static RedisRateLimiter limiter(HmsRedisClient client) {
        return new RedisRateLimiter(client, PREFIX);
    }

    @Test
    void allowsRequestsWithinLimit() throws Exception {
        Store store = new Store(new HashMap<>(), new HashMap<>(), new AtomicLong(1_700_000_000L));
        try (FakeRedisServer server = server(store)) {
            try (HmsRedisClient client = new HmsRedisClient("127.0.0.1", server.port(), "", 2000)) {
                RedisRateLimiter limiter = limiter(client);
                for (int i = 0; i < 3; i++) {
                    RateLimitResult result = limiter.tryAcquire("client|/api/v1/auth/**", 3, 60);
                    assertTrue(result.allowed(), "attempt " + i + " should be allowed");
                }
            }
            server.assertNoFailure();
        }
    }

    @Test
    void rejectsExceedingRequestsWithRetryAfter() throws Exception {
        Store store = new Store(new HashMap<>(), new HashMap<>(), new AtomicLong(1_700_000_000L));
        try (FakeRedisServer server = server(store)) {
            try (HmsRedisClient client = new HmsRedisClient("127.0.0.1", server.port(), "", 2000)) {
                RedisRateLimiter limiter = limiter(client);
                for (int i = 0; i < 3; i++) {
                    assertTrue(limiter.tryAcquire("client|/route", 3, 60).allowed());
                }
                RateLimitResult rejected = limiter.tryAcquire("client|/route", 3, 60);
                assertFalse(rejected.allowed());
                assertTrue(rejected.retryAfterSeconds() > 0);
                assertTrue(rejected.retryAfterSeconds() <= 60);
            }
            server.assertNoFailure();
        }
    }

    @Test
    void counterResetsAfterWindowExpiry() throws Exception {
        Store store = new Store(new HashMap<>(), new HashMap<>(), new AtomicLong(1_700_000_000L));
        try (FakeRedisServer server = server(store)) {
            try (HmsRedisClient client = new HmsRedisClient("127.0.0.1", server.port(), "", 2000)) {
                RedisRateLimiter limiter = limiter(client);
                assertTrue(limiter.tryAcquire("client|/route", 2, 60).allowed());
                assertTrue(limiter.tryAcquire("client|/route", 2, 60).allowed());
                assertFalse(limiter.tryAcquire("client|/route", 2, 60).allowed());

                store.nowSeconds().addAndGet(61);

                assertTrue(limiter.tryAcquire("client|/route", 2, 60).allowed());
                assertEquals(1L, store.counts().get(PREFIX + "client|/route"));
            }
            server.assertNoFailure();
        }
    }
}

package com.hms.common.redis;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HmsRedisClientTest {

    private HmsRedisClient client(String password, FakeRedisServer server) {
        return new HmsRedisClient("127.0.0.1", server.port(), password, 2000);
    }

    @Test
    void pingReturnsSimpleStringReply() throws Exception {
        try (FakeRedisServer server = new FakeRedisServer(command -> "+PONG\r\n")) {
            try (HmsRedisClient client = client("", server)) {
                assertEquals("PONG", client.ping());
            }
            server.assertNoFailure();
        }
    }

    @Test
    void incrParsesIntegerReply() throws Exception {
        try (FakeRedisServer server = new FakeRedisServer(command -> ":42\r\n")) {
            try (HmsRedisClient client = client("", server)) {
                assertEquals(42L, client.incr("hms:ratelimit:k"));
            }
            server.assertNoFailure();
        }
    }

    @Test
    void setSendsSetexWithTtlAndValue() throws Exception {
        AtomicReference<String[]> captured = new AtomicReference<>();
        try (FakeRedisServer server = new FakeRedisServer(command -> {
            captured.set(new String[]{command.name(), command.args().get(0), command.args().get(1), command.args().get(2)});
            return "+OK\r\n";
        })) {
            try (HmsRedisClient client = client("", server)) {
                assertEquals("OK", client.set("k", "v", 3600));
            }
            server.assertNoFailure();
        }
        String[] command = captured.get();
        assertEquals("SETEX", command[0]);
        assertEquals("k", command[1]);
        assertEquals("3600", command[2]);
        assertEquals("v", command[3]);
    }

    @Test
    void getReturnsNullForNilBulkReply() throws Exception {
        try (FakeRedisServer server = new FakeRedisServer(command -> "$-1\r\n")) {
            try (HmsRedisClient client = client("", server)) {
                assertNull(client.get("missing"));
            }
            server.assertNoFailure();
        }
    }

    @Test
    void getReadsBulkReplyValue() throws Exception {
        try (FakeRedisServer server = new FakeRedisServer(command -> "$5\r\nhello\r\n")) {
            try (HmsRedisClient client = client("", server)) {
                assertEquals("hello", client.get("k"));
            }
            server.assertNoFailure();
        }
    }

    @Test
    void redisErrorReplyFailsClosed() throws Exception {
        try (FakeRedisServer server = new FakeRedisServer(command -> "-ERR OOM command not allowed\r\n")) {
            try (HmsRedisClient client = client("", server)) {
                assertThrows(RedisConnectionException.class, () -> client.set("k", "v", 60));
            }
            server.assertNoFailure();
        }
    }

    @Test
    void unreachableServerFailsClosed() throws Exception {
        int port;
        try (FakeRedisServer closed = new FakeRedisServer(command -> "-ERR unused\r\n")) {
            port = closed.port();
        }
        try (HmsRedisClient client = new HmsRedisClient("127.0.0.1", port, "", 500)) {
            assertThrows(RedisConnectionException.class, () -> client.ping());
        }
    }

    @Test
    void authenticatesOnceWhenPasswordConfigured() throws Exception {
        AtomicReference<List<String>> firstCommand = new AtomicReference<>();
        try (FakeRedisServer server = new FakeRedisServer(command -> {
            firstCommand.compareAndSet(null, command.args());
            return command.name().equals("AUTH") ? "+OK\r\n" : "+PONG\r\n";
        })) {
            try (HmsRedisClient client = client("s3cret", server)) {
                assertEquals("PONG", client.ping());
            }
            server.assertNoFailure();
        }
        List<String> args = firstCommand.get();
        assertTrue(args.size() == 1 && "s3cret".equals(args.get(0)));
    }
}
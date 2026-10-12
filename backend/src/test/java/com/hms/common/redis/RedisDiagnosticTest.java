package com.hms.common.redis;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RedisDiagnosticTest {

    @Test
    void twoPingsOnSameConnection() throws Exception {
        try (FakeRedisServer server = new FakeRedisServer(command -> "+PONG\r\n")) {
            try (HmsRedisClient client = new HmsRedisClient("127.0.0.1", server.port(), "", 2000)) {
                assertEquals("PONG", client.ping());
                System.err.println("FIRST PING OK");
                assertEquals("PONG", client.ping());
                System.err.println("SECOND PING OK");
            }
            server.assertNoFailure();
        }
    }
}
package com.hms.testing;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Uses an explicitly supplied disposable PostgreSQL database or a Testcontainer.
 *
 * <p>Every {@code @DynamicPropertySource} test class produces a distinct Spring context cache
 * key, so a full suite run caches one context (and one Hikari pool) per integration test class.
 * The default Hikari pool (max/min-idle 10) therefore opened ~10 connections per class and, on a
 * suite of a dozen-plus classes, exhausted the server's connection limit
 * ({@code FATAL: sorry, too many clients already}). Tests bind a deliberately small, self-cleaning
 * pool ({@link #TEST_POOL_SIZE} idle-releasing connections per context) and the container allows
 * additional headroom, so the whole suite runs in a single JVM without manual cleanup.</p>
 */
public final class PostgresTestDatabase implements AutoCloseable {

    /** Upper bound for each cached test context's connection pool. */
    private static final int TEST_POOL_SIZE = 8;
    /** PostgreSQL {@code max_connections} for the disposable Testcontainer. */
    private static final int TEST_MAX_CONNECTIONS = 200;

    private static PostgreSQLContainer container;
    private PostgresTestDatabase() { }

    public static boolean available() {
        return System.getProperty("hms.test.jdbc-url") != null
                || DockerClientFactory.instance().isDockerAvailable();
    }

    public static synchronized void configure(DynamicPropertyRegistry registry) {
        String url = System.getProperty("hms.test.jdbc-url");
        if (url != null) {
            if (url.contains("hms_saas")) {
                throw new IllegalArgumentException("Integration tests must never target an hms_saas database");
            }
            if (!url.matches("jdbc:postgresql://(localhost|127\\.0\\.0\\.1):[0-9]+/hms_test(_[A-Za-z0-9]+)*(\\?.*)?")) {
                throw new IllegalArgumentException("External integration tests require a loopback hms_test database");
            }
            String user = System.getProperty("hms.test.jdbc-user", "hms_test");
            String password = System.getProperty("hms.test.jdbc-password", "");
            registry.add("spring.datasource.url", () -> url);
            registry.add("spring.datasource.username", () -> user);
            registry.add("spring.datasource.password", () -> password);
            registry.add("spring.flyway.url", () -> url);
            registry.add("spring.flyway.user", () -> user);
            registry.add("spring.flyway.password", () -> password);
        } else {
            if (container == null) {
                container = new PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine"));
                container = container.withDatabaseName("hms_test");
                container = container.withUsername("hms_test");
                container = container.withPassword("hms_test");
                container = container.withCommand("postgres", "-c",
                        "max_connections=" + TEST_MAX_CONNECTIONS);
                container.start();
                // Ryuk removes the container after JVM exit, after Spring has closed its contexts.
            }
            registry.add("spring.datasource.url", container::getJdbcUrl);
            registry.add("spring.datasource.username", container::getUsername);
            registry.add("spring.datasource.password", container::getPassword);
            registry.add("spring.flyway.url", container::getJdbcUrl);
            registry.add("spring.flyway.user", container::getUsername);
            registry.add("spring.flyway.password", container::getPassword);
        }
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        // Exercise durable notifications without sending real emails or racing background workers.
        registry.add("hms.mail.enabled", () -> false);
        registry.add("hms.notification.gateway.enabled", () -> false);
        registry.add("hms.notification.worker.enabled", () -> false);
        registry.add("hms.notification.immediate-dispatch.enabled", () -> false);
        // Bound and self-clean each cached context's pool so the suite cannot exhaust connections.
        registry.add("spring.datasource.hikari.maximum-pool-size", () -> TEST_POOL_SIZE);
        registry.add("spring.datasource.hikari.minimum-idle", () -> 1);
        registry.add("spring.datasource.hikari.idle-timeout", () -> 10_000);
        registry.add("spring.datasource.hikari.max-lifetime", () -> 60_000);
        registry.add("spring.datasource.hikari.keepalive-time", () -> 0);
        registry.add("spring.datasource.hikari.connection-timeout", () -> 30_000);
    }

    public static synchronized void closeAll() {
        if (container != null) {
            container.stop();
            container = null;
        }
    }

    @Override
    public void close() {
        closeAll();
    }
}

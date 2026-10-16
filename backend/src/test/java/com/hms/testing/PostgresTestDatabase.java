package com.hms.testing;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Uses an explicitly supplied disposable PostgreSQL database or a Testcontainer. */
public final class PostgresTestDatabase implements AutoCloseable {
    private static PostgreSQLContainer container;
    private PostgresTestDatabase() { }

    public static boolean available() {
        return System.getProperty("hms.test.jdbc-url") != null
                || DockerClientFactory.instance().isDockerAvailable();
    }

    public static synchronized void configure(DynamicPropertyRegistry registry) {
        String url = System.getProperty("hms.test.jdbc-url");
        if (url != null) {
            if (!url.matches("jdbc:postgresql://(localhost|127\\.0\\.0\\.1):[0-9]+/hms_test")) {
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
                container = new PostgreSQLContainer(DockerImageName.parse("postgres:14-alpine"));
                container = container.withDatabaseName("hms_test");
                container = container.withUsername("hms_test");
                container = container.withPassword("hms_test");
                container.start();
            }
            registry.add("spring.datasource.url", container::getJdbcUrl);
            registry.add("spring.datasource.username", container::getUsername);
            registry.add("spring.datasource.password", container::getPassword);
            registry.add("spring.flyway.url", container::getJdbcUrl);
            registry.add("spring.flyway.user", container::getUsername);
            registry.add("spring.flyway.password", container::getPassword);
        }
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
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

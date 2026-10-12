package com.hms.testing;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Uses an explicitly supplied disposable PostgreSQL database or a Testcontainer. */
public final class PostgresTestDatabase {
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
            registry.add("spring.datasource.url", () -> url);
            registry.add("spring.datasource.username", () -> System.getProperty("hms.test.jdbc-user", "hms_test"));
            registry.add("spring.datasource.password", () -> System.getProperty("hms.test.jdbc-password", ""));
        } else {
            if (container == null) {
                container = new PostgreSQLContainer("postgres:14-alpine")
                        .withDatabaseName("hms_test").withUsername("hms_test").withPassword("hms_test");
                container.start();
            }
            registry.add("spring.datasource.url", container::getJdbcUrl);
            registry.add("spring.datasource.username", container::getUsername);
            registry.add("spring.datasource.password", container::getPassword);
        }
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }
}

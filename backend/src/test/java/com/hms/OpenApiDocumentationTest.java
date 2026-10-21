package com.hms;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.config.JacksonConfiguration;
import com.hms.config.OpenApiConfiguration;
import com.hms.config.SecurityFoundationConfig;
import com.hms.common.response.ApiErrorResponseWriter;
import com.hms.security.HmsJwtAuthenticationConverter;
import com.hms.common.web.RequestIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** Boots real MVC, springdoc, Swagger resources and security; business dependencies are never invoked. */
@SpringBootTest(classes = OpenApiDocumentationTest.DocumentationApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.profiles.active=test,openapi-doc-test", "logging.level.root=WARN", "springdoc.api-docs.enabled=true", "springdoc.swagger-ui.enabled=true"})
class OpenApiDocumentationTest {
    @Autowired Environment environment;
    @Autowired ObjectMapper mapper;
    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mappings;

    @Configuration(proxyBeanMethods = false)
    @Profile("openapi-doc-test")
    @EnableAutoConfiguration
    @ComponentScan(basePackages = "com.hms", useDefaultFilters = false,
            includeFilters = @ComponentScan.Filter(type = FilterType.ANNOTATION, classes = RestController.class),
            excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX, pattern = ".*Tests?\\$\\w+"))
    @Import({OpenApiConfiguration.class, SecurityFoundationConfig.class, JacksonConfiguration.class,
            ApiErrorResponseWriter.class, RequestIdFilter.class})
    static class DocumentationApplication {
        @Bean JwtDecoder jwtDecoder() { return mock(JwtDecoder.class); }
        @Bean HmsJwtAuthenticationConverter jwtConverter() { return mock(HmsJwtAuthenticationConverter.class); }

        @Bean static BeanFactoryPostProcessor mockControllerDependencies() {
            return factory -> {
                for (String name : factory.getBeanDefinitionNames()) {
                    Class<?> type = factory.getType(name, false);
                    if (type == null || !type.getName().startsWith("com.hms")
                            || !type.isAnnotationPresent(RestController.class)) continue;
                    for (var constructor : type.getConstructors()) {
                        for (Class<?> dependency : constructor.getParameterTypes()) {
                            if (factory.getBeanNamesForType(dependency, true, false).length == 0) {
                                factory.registerSingleton("documentationMock:" + dependency.getName(), mock(dependency));
                            }
                        }
                    }
                }
            };
        }
    }

    private HttpResponse<String> get(HttpClient client, String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:"
                        + environment.getProperty("local.server.port") + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void documentsEveryRuntimeRouteAndServesUsableSwaggerWithoutDatabaseWrites() throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var response = get(client, "/v3/api-docs");
            assertThat(response.statusCode()).isEqualTo(200);
            Files.createDirectories(Path.of("target"));
            Files.writeString(Path.of("target/openapi-review.json"), response.body());
            JsonNode spec = mapper.readTree(response.body());
            assertThat(spec.path("openapi").asText()).startsWith("3.0.");
            Set<String> expected = new HashSet<>();
            mappings.getHandlerMethods().forEach((mapping, handler) -> {
                if (!handler.getBeanType().getPackageName().startsWith("com.hms")) return;
                for (String path : mapping.getPatternValues()) {
                    if (!path.startsWith("/api/v1/")) continue;
                    mapping.getMethodsCondition().getMethods().forEach(method -> expected.add(method.name() + " " + path));
                }
            });
            Set<String> actual = new HashSet<>();
            Set<String> ids = new HashSet<>();
            spec.path("paths").properties().forEach(entry -> entry.getValue().properties().forEach(verb -> {
                actual.add(verb.getKey().toUpperCase() + " " + entry.getKey());
                JsonNode operation = verb.getValue();
                assertThat(operation.path("summary").asText())
                        .as("summary for %s %s", verb.getKey().toUpperCase(), entry.getKey()).isNotBlank();
                assertThat(operation.path("description").asText()).isNotBlank();
                assertThat(operation.path("tags").size()).isEqualTo(1);
                assertThat(ids.add(operation.path("operationId").asText())).isTrue();
                assertThat(operation.path("responses").has("400")).isTrue();
                operation.path("parameters").forEach(parameter -> assertThat(parameter.path("name").asText())
                        .isNotIn("requestId", "authorization", "Authorization"));
            }));
            assertThat(actual).containsExactlyInAnyOrderElementsOf(expected);
            JsonNode inventory = mapper.readTree(Files.readString(Path.of("docs/api-inventory.json")));
            Set<String> listed = new HashSet<>();
            inventory.forEach(row -> listed.add(row.path("method").asText() + " " + row.path("endpoint").asText()));
            assertThat(listed).containsExactlyInAnyOrderElementsOf(expected);
            assertThat(spec.at("/paths/~1api~1v1~1auth~1login/post/security").size()).isZero();
            assertThat(spec.at("/paths/~1api~1v1~1patients/get/security/0/staffJwt").isArray()).isTrue();
            assertThat(spec.at("/paths/~1api~1v1~1portal~1me/get/security/0/portalSession").isArray()).isTrue();
            assertThat(spec.at("/paths/~1api~1v1~1webhooks~1payments~1patient/post/security/0/webhookSignature").isArray()).isTrue();
            assertThat(spec.at("/components/schemas/LoginRequest/required").toString()).contains("email", "password");
            assertThat(spec.at("/components/schemas/LoginRequest/properties/email/maxLength").asInt()).isEqualTo(255);
            assertThat(spec.at("/paths/~1api~1v1~1webhooks~1payments~1patient/post/requestBody/content/application~1json/schema/$ref").asText())
                    .endsWith("/PatientPaymentWebhookRequest");
            assertReferencesResolve(spec, spec);
            var yaml = get(client, "/v3/api-docs.yaml");
            assertThat(yaml.statusCode()).isEqualTo(200);
            assertThat(yaml.body()).contains("openapi: 3.0.");
            var redirect = get(client, "/api-docs");
            assertThat(redirect.statusCode()).isBetween(300, 399);
            assertThat(get(client, "/swagger-ui/index.html").body()).contains("Swagger UI");
            assertThat(get(client, "/v3/api-docs/swagger-config").statusCode()).isEqualTo(200);
            assertThat(get(client, "/api/v1/patients").statusCode()).isEqualTo(401);
            Files.writeString(Path.of("docs/openapi.json"), mapper.writerWithDefaultPrettyPrinter().writeValueAsString(spec) + "\n");
            Files.writeString(Path.of("docs/openapi.yaml"), yaml.body());
            System.out.println("Verified " + actual.size() + " API operations; JSON/YAML exported to docs/.");
        }
    }

    private static void assertReferencesResolve(JsonNode root, JsonNode node) {
        if (node.isObject() && node.has("$ref")) {
            String reference = node.path("$ref").asText();
            assertThat(reference).startsWith("#/");
            assertThat(root.at(reference.substring(1)).isMissingNode()).as(reference).isFalse();
        }
        if (node.isContainerNode()) node.forEach(child -> assertReferencesResolve(root, child));
    }
}

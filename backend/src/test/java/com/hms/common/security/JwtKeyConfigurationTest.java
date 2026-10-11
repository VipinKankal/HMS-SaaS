package com.hms.common.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.env.MockEnvironment;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtKeyConfigurationTest {

    @TempDir
    Path temporaryDirectory;

    private final JwtKeyConfiguration configuration = new JwtKeyConfiguration();
    private final DefaultResourceLoader resourceLoader = new DefaultResourceLoader();

    @Test
    void requiresExternalKeyOutsideDevelopmentAndTestProfiles() {
        MockEnvironment environment = environmentWithProfile("prod");

        assertThatThrownBy(() -> configuration.jwtKeyPair(environment, resourceLoader))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("hms.security.jwt.private-key-location")
                .hasMessageNotContaining("BEGIN PRIVATE KEY");
    }

    @Test
    void generatesEphemeralKeyOnlyForDevelopmentWhenNoKeyIsConfigured() {
        MockEnvironment environment = environmentWithProfile("dev");

        var keyPair = configuration.jwtKeyPair(environment, resourceLoader);

        assertThat(keyPair.getPrivate().getEncoded()).isNotEmpty();
        assertThat(keyPair.getPublic().getEncoded()).isNotEmpty();
    }

    @Test
    void loadsPkcs8RsaPrivateKeyFromExternalLocation() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var original = generator.generateKeyPair();
        Path keyFile = temporaryDirectory.resolve("jwt-private.pem");
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(original.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        Files.writeString(keyFile, pem, StandardCharsets.US_ASCII);
        MockEnvironment environment = environmentWithProfile("prod");
        environment.setProperty("hms.security.jwt.private-key-location", keyFile.toUri().toString());

        var loaded = configuration.jwtKeyPair(environment, resourceLoader);

        assertThat(loaded.getPrivate().getEncoded()).isEqualTo(original.getPrivate().getEncoded());
        assertThat(loaded.getPublic().getEncoded()).isEqualTo(original.getPublic().getEncoded());
    }

    @Test
    void rejectsInvalidExternalPrivateKeyWithoutEchoingIt() throws Exception {
        Path keyFile = temporaryDirectory.resolve("invalid.pem");
        Files.writeString(keyFile, "not-a-private-key", StandardCharsets.US_ASCII);
        MockEnvironment environment = environmentWithProfile("prod");
        environment.setProperty("hms.security.jwt.private-key-location", keyFile.toUri().toString());

        assertThatThrownBy(() -> configuration.jwtKeyPair(environment, resourceLoader))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("invalid or unreadable")
                .hasMessageNotContaining("not-a-private-key");
    }
    private static MockEnvironment environmentWithProfile(String profile) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profile);
        return environment;
    }
}

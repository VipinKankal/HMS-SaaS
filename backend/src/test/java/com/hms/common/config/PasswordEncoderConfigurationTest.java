package com.hms.common.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordEncoderConfigurationTest {

    @Test
    void passwordEncoderStoresOnlyAdaptiveHashesAndVerifiesTheOriginal() {
        PasswordEncoder encoder = new SecurityFoundationConfig().passwordEncoder();
        String rawPassword = "Correct horse battery staple!";

        String firstHash = encoder.encode(rawPassword);
        String secondHash = encoder.encode(rawPassword);

        assertThat(firstHash).isNotEqualTo(rawPassword);
        assertThat(firstHash).isNotEqualTo(secondHash);
        assertThat(encoder.matches(rawPassword, firstHash)).isTrue();
        assertThat(encoder.matches("wrong password", firstHash)).isFalse();
    }
}

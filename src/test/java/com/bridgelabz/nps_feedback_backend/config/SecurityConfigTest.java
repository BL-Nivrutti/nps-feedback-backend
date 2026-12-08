package com.bridgelabz.nps_feedback_backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityConfigTest {

    private final SecurityConfig securityConfig = new SecurityConfig(null, new CorsProperties());

    @Test
    void passwordEncoderUsesBcryptStrength12() {
        PasswordEncoder encoder = securityConfig.passwordEncoder();
        String hash = encoder.encode("SecretPass#123");

        assertThat(hash).startsWith("$2a$12$");
        assertThat(encoder.matches("SecretPass#123", hash)).isTrue();
        assertThat(encoder.matches("WrongPass", hash)).isFalse();
    }
}

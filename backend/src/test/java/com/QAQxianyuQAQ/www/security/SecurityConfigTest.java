package com.QAQxianyuQAQ.www.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class SecurityConfigTest {
    @Test
    void passwordsUseBcryptWithCostTwelve() {
        PasswordEncoder encoder = new SecurityConfig().passwordEncoder();

        String encoded = encoder.encode("Sacc-Weekly-Test-Password");

        assertThat(encoded).matches("^\\$2[ayb]\\$12\\$.*");
        assertThat(encoder.matches("Sacc-Weekly-Test-Password", encoded)).isTrue();
    }
}

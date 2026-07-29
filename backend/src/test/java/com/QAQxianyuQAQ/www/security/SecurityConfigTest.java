package com.QAQxianyuQAQ.www.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

class SecurityConfigTest {
    @Test
    void passwordsUseBcryptWithCostTwelve() {
        PasswordEncoder encoder = new SecurityConfig().passwordEncoder();

        String encoded = encoder.encode("Sacc-Weekly-Test-Password");

        assertThat(encoded).matches("^\\$2[ayb]\\$12\\$.*");
        assertThat(encoder.matches("Sacc-Weekly-Test-Password", encoded)).isTrue();
    }

    @Test
    void corsAcceptsAnyRequestOrigin() {
        UrlBasedCorsConfigurationSource source = (UrlBasedCorsConfigurationSource)
                new SecurityConfig().corsConfigurationSource();
        var configuration = source.getCorsConfiguration(
                new MockHttpServletRequest("OPTIONS", "/api/v1/auth/login"));

        assertThat(configuration).isNotNull();
        assertThat(configuration.getAllowedOriginPatterns()).containsExactly("*");
        assertThat(configuration.getAllowCredentials()).isTrue();
    }
}

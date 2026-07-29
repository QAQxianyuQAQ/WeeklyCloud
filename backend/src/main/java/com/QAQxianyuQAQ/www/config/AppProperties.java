package com.QAQxianyuQAQ.www.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String baseUrl,
        List<String> allowedOrigins,
        boolean localCookie,
        Jwt jwt,
        Storage storage,
        Mail mail
) {
    public record Jwt(String issuer, Duration accessTtl, String privateKey, String publicKey) {}

    public record Storage(
            String type,
            String localDirectory,
            String ossEndpoint,
            String ossRegion,
            String ossBucket,
            String ossRamRole,
            String ossAccessKeyId,
            String ossAccessKeySecret
    ) {}

    public record Mail(boolean enabled, String from) {}
}

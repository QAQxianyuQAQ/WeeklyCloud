package com.QAQxianyuQAQ.www.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.QAQxianyuQAQ.www.config.AppProperties;
import com.QAQxianyuQAQ.www.entity.UserAccount;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class JwtServiceTest {
    @Test
    void issuedTokenRoundTripsSecurityClaims() {
        AppProperties properties = new AppProperties("http://localhost:8080", List.of(), true,
                new AppProperties.Jwt("sacc-weekly-test", Duration.ofMinutes(15), "", ""),
                new AppProperties.Storage("local", "target/test-media", "", "", "", "", "", ""),
                new AppProperties.Mail(false, "no-reply@example.test"));
        JwtService service = new JwtService(properties);
        UserAccount user = new UserAccount();
        user.setId(12L);
        user.setDepartmentId(3L);
        user.setRole("LEADER");
        user.setTokenVersion(4);

        JwtService.IssuedAccessToken issued = service.issue(user);
        JwtService.AccessClaims claims = service.verify(issued.value());

        assertThat(claims).isNotNull();
        assertThat(claims.userId()).isEqualTo(12L);
        assertThat(claims.departmentId()).isEqualTo(3L);
        assertThat(claims.role()).isEqualTo("LEADER");
        assertThat(claims.tokenVersion()).isEqualTo(4);
        assertThat(claims.expiresAt()).isEqualTo(issued.expiresAt());
    }

    @Test
    void malformedTokenIsRejected() {
        AppProperties properties = new AppProperties("http://localhost:8080", List.of(), true,
                new AppProperties.Jwt("sacc-weekly-test", Duration.ofMinutes(15), "", ""),
                new AppProperties.Storage("local", "target/test-media", "", "", "", "", "", ""),
                new AppProperties.Mail(false, "no-reply@example.test"));

        assertThat(new JwtService(properties).verify("not-a-jwt")).isNull();
    }
}

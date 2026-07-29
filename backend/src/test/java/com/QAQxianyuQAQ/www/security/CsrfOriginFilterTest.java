package com.QAQxianyuQAQ.www.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CsrfOriginFilterTest {
    private final CsrfOriginFilter filter = new CsrfOriginFilter(new ObjectMapper());

    @Test
    void publicWriteAcceptsAnyRequestOrigin() throws Exception {
        MockHttpServletRequest request = request("/api/v1/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isSameAs(request);
    }

    @Test
    void protectedWriteStillRequiresMatchingCsrfToken() throws Exception {
        MockHttpServletRequest request = request("/api/v1/reports");
        request.setCookies(new Cookie(CookieService.CSRF, "csrf-token"));
        request.addHeader("X-CSRF-Token", "csrf-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isSameAs(request);
    }

    private MockHttpServletRequest request(String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
        request.addHeader("Origin", "http://192.0.2.10:5174");
        return request;
    }
}

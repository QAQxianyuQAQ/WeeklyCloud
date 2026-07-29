package com.QAQxianyuQAQ.www.security;

import com.QAQxianyuQAQ.www.config.AppProperties;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

@Service
public class CookieService {
    public static final String ACCESS = "sacc_access";
    public static final String REFRESH = "sacc_refresh";
    public static final String CSRF = "sacc_csrf";
    private final AppProperties properties;

    public CookieService(AppProperties properties) {
        this.properties = properties;
    }

    public void writeSession(HttpHeaders headers, String access, String refresh, String csrf,
                             Duration refreshTtl) {
        headers.add(HttpHeaders.SET_COOKIE, cookie(ACCESS, access, "/api", true,
                properties.jwt().accessTtl()).toString());
        headers.add(HttpHeaders.SET_COOKIE, cookie(REFRESH, refresh, "/api/v1/auth", true,
                refreshTtl).toString());
        headers.add(HttpHeaders.SET_COOKIE, cookie(CSRF, csrf, "/", false, refreshTtl).toString());
    }

    public void clearSession(HttpHeaders headers) {
        headers.add(HttpHeaders.SET_COOKIE, clear(ACCESS, "/api", true).toString());
        headers.add(HttpHeaders.SET_COOKIE, clear(REFRESH, "/api/v1/auth", true).toString());
        headers.add(HttpHeaders.SET_COOKIE, clear(CSRF, "/", false).toString());
    }

    private ResponseCookie cookie(String name, String value, String path, boolean httpOnly, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(httpOnly)
                .secure(!properties.localCookie())
                .sameSite("Lax")
                .path(path)
                .maxAge(maxAge)
                .build();
    }

    private ResponseCookie clear(String name, String path, boolean httpOnly) {
        return cookie(name, "", path, httpOnly, Duration.ZERO);
    }
}

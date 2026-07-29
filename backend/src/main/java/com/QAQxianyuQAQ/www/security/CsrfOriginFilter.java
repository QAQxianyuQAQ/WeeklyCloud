package com.QAQxianyuQAQ.www.security;

import com.QAQxianyuQAQ.www.config.AppProperties;
import com.QAQxianyuQAQ.www.util.HashUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

public class CsrfOriginFilter extends OncePerRequestFilter {
    private static final Set<String> SAFE = Set.of("GET", "HEAD", "OPTIONS", "TRACE");
    private static final Set<String> PUBLIC_WRITES = Set.of(
            "/api/v1/auth/register", "/api/v1/auth/login",
            "/api/v1/auth/forgot-password", "/api/v1/auth/reset-password");
    private final AppProperties properties;
    private final ObjectMapper objectMapper;

    public CsrfOriginFilter(AppProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (SAFE.contains(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }
        if (!validOrigin(request)) {
            reject(response, "ORIGIN_INVALID", "请求来源不受信任");
            return;
        }
        if (!PUBLIC_WRITES.contains(request.getRequestURI())) {
            String csrfCookie = JwtAuthenticationFilter.cookie(request, CookieService.CSRF);
            String csrfHeader = request.getHeader("X-CSRF-Token");
            if (!HashUtils.constantTimeEquals(csrfCookie, csrfHeader)) {
                reject(response, "CSRF_INVALID", "CSRF 校验失败");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private boolean validOrigin(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        if (origin == null || origin.isBlank()) {
            String referer = request.getHeader("Referer");
            if (referer != null && !referer.isBlank()) {
                try {
                    URI uri = URI.create(referer);
                    origin = uri.getScheme() + "://" + uri.getAuthority();
                } catch (IllegalArgumentException ignored) {
                    return false;
                }
            }
        }
        if (origin == null || origin.isBlank()) return properties.localCookie();
        return properties.allowedOrigins().stream().anyMatch(origin::equals);
    }

    private void reject(HttpServletResponse response, String code, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), new FilterError(code, message, null,
                com.QAQxianyuQAQ.www.filter.RequestIdFilter.currentRequestId()));
    }

    private record FilterError(String code, String message, Object data, String requestId) {}
}

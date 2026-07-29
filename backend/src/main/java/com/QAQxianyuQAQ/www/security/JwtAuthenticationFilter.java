package com.QAQxianyuQAQ.www.security;

import com.QAQxianyuQAQ.www.entity.UserAccount;
import com.QAQxianyuQAQ.www.mapper.IdentityMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final IdentityMapper identityMapper;

    public JwtAuthenticationFilter(JwtService jwtService, IdentityMapper identityMapper) {
        this.jwtService = jwtService;
        this.identityMapper = identityMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String raw = cookie(request, CookieService.ACCESS);
        JwtService.AccessClaims claims = raw == null ? null : jwtService.verify(raw);
        if (claims != null) {
            UserAccount account = identityMapper.findById(claims.userId());
            if (account != null && "ACTIVE".equals(account.getStatus())
                    && account.getTokenVersion() == claims.tokenVersion()) {
                CurrentUser principal = CurrentUser.from(account, claims.expiresAt());
                var authentication = new UsernamePasswordAuthenticationToken(
                        principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + account.getRole())));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }
        chain.doFilter(request, response);
    }

    static String cookie(HttpServletRequest request, String name) {
        if (request.getCookies() == null) return null;
        return Arrays.stream(request.getCookies())
                .filter(cookie -> name.equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }
}

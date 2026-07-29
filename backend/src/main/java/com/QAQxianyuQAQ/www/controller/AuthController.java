package com.QAQxianyuQAQ.www.controller;

import com.QAQxianyuQAQ.www.common.response.ApiResponse;
import com.QAQxianyuQAQ.www.dto.AuthRequests;
import com.QAQxianyuQAQ.www.exception.ApiException;
import com.QAQxianyuQAQ.www.service.AuthService;
import com.QAQxianyuQAQ.www.security.CookieService;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService service;
    private final CookieService cookies;

    public AuthController(AuthService service, CookieService cookies) {
        this.service = service;
        this.cookies = cookies;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<Map<String, Object>>> register(
            @Valid @RequestBody AuthRequests.Register request, HttpServletRequest httpRequest) {
        return sessionResponse(service.register(request, httpRequest.getHeader("User-Agent")), HttpStatus.CREATED);
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<Map<String, Object>>> login(
            @Valid @RequestBody AuthRequests.Login request, HttpServletRequest httpRequest) {
        return sessionResponse(service.login(request, httpRequest.getHeader("User-Agent")), HttpStatus.OK);
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<Map<String, Object>>> refresh(HttpServletRequest request) {
        return sessionResponse(service.refresh(cookie(request, CookieService.REFRESH),
                request.getHeader("User-Agent")), HttpStatus.OK);
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest request) {
        service.logout(cookie(request, CookieService.REFRESH));
        HttpHeaders headers = new HttpHeaders();
        cookies.clearSession(headers);
        return new ResponseEntity<>(ApiResponse.empty(), headers, HttpStatus.OK);
    }

    @GetMapping("/session")
    public ApiResponse<Map<String, Object>> session(@AuthenticationPrincipal CurrentUser currentUser) {
        if (currentUser == null) throw ApiException.unauthorized();
        return ApiResponse.ok(service.session(currentUser));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Valid @RequestBody AuthRequests.ForgotPassword request) {
        service.forgotPassword(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.empty());
    }

    @PostMapping("/reset-password")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody AuthRequests.ResetPassword request) {
        service.resetPassword(request);
        return ApiResponse.empty();
    }

    private ResponseEntity<ApiResponse<Map<String, Object>>> sessionResponse(
            AuthService.SessionIssue issue, HttpStatus status) {
        HttpHeaders headers = new HttpHeaders();
        cookies.writeSession(headers, issue.accessToken(), issue.refreshToken(), issue.csrfToken(), issue.refreshTtl());
        return new ResponseEntity<>(status == HttpStatus.CREATED
                ? ApiResponse.created(issue.data()) : ApiResponse.ok(issue.data()), headers, status);
    }

    private String cookie(HttpServletRequest request, String name) {
        if (request.getCookies() == null) return null;
        return Arrays.stream(request.getCookies()).filter(value -> name.equals(value.getName()))
                .map(Cookie::getValue).findFirst().orElse(null);
    }
}

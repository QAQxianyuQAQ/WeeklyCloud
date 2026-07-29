package com.QAQxianyuQAQ.www.service;

import com.QAQxianyuQAQ.www.exception.ApiException;
import com.QAQxianyuQAQ.www.util.HashUtils;
import com.QAQxianyuQAQ.www.util.TextSanitizer;
import com.QAQxianyuQAQ.www.dto.AuthRequests;
import com.QAQxianyuQAQ.www.dto.PasswordResetRequested;
import com.QAQxianyuQAQ.www.entity.RefreshTokenRecord;
import com.QAQxianyuQAQ.www.entity.UserAccount;
import com.QAQxianyuQAQ.www.mapper.IdentityMapper;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import com.QAQxianyuQAQ.www.security.JwtService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final Duration NORMAL_REFRESH_TTL = Duration.ofDays(7);
    private static final Duration REMEMBER_REFRESH_TTL = Duration.ofDays(30);
    private final IdentityMapper mapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RateLimitService rateLimit;
    private final ApplicationEventPublisher events;
    private final String dummyHash;

    public AuthService(IdentityMapper mapper, PasswordEncoder passwordEncoder, JwtService jwtService,
                       RateLimitService rateLimit, ApplicationEventPublisher events) {
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.rateLimit = rateLimit;
        this.events = events;
        this.dummyHash = passwordEncoder.encode(HashUtils.randomToken(16) + "1a");
    }

    @Transactional
    public SessionIssue register(AuthRequests.Register request, String userAgent) {
        rateLimit.check("register:" + HashUtils.sha256(request.studentNo().toUpperCase(Locale.ROOT)),
                5, Duration.ofMinutes(10));
        long departmentId = parseId(request.departmentId());
        if (!mapper.activeDepartmentExists(departmentId)) throw ApiException.badRequest("部门不存在或已停用");

        UserAccount user = new UserAccount();
        user.setStudentNo(request.studentNo().toUpperCase(Locale.ROOT));
        user.setName(TextSanitizer.plainText(request.name()));
        user.setSchoolEmail(blankToNull(request.schoolEmail()));
        user.setDepartmentId(departmentId);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        mapper.insertUser(user);
        return createSession(mapper.findById(user.getId()), false, null, userAgent);
    }

    @Transactional
    public SessionIssue login(AuthRequests.Login request, String userAgent) {
        String studentNo = request.studentNo().toUpperCase(Locale.ROOT);
        rateLimit.check("login:" + HashUtils.sha256(studentNo), 20, Duration.ofMinutes(10));
        UserAccount user = mapper.findByStudentNo(studentNo);
        String encoded = user == null ? dummyHash : user.getPasswordHash();
        boolean passwordMatches = passwordEncoder.matches(request.password(), encoded);
        boolean usable = user != null && "ACTIVE".equals(user.getStatus())
                && (user.getLockedUntil() == null || !user.getLockedUntil().isAfter(Instant.now()));
        if (!passwordMatches || !usable) {
            if (user != null && "ACTIVE".equals(user.getStatus())) mapper.recordLoginFailure(user.getId());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "学号或密码不正确");
        }
        mapper.recordLoginSuccess(user.getId());
        return createSession(mapper.findById(user.getId()), request.rememberMe(), null, userAgent);
    }

    @Transactional
    public SessionIssue refresh(String rawRefreshToken, String userAgent) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) throw ApiException.unauthorized();
        RefreshTokenRecord old = mapper.lockRefreshToken(HashUtils.sha256(rawRefreshToken));
        if (old == null) throw ApiException.unauthorized();
        if (old.getRevokedAt() != null) {
            mapper.revokeRefreshFamily(old.getFamilyId(), "REPLAY_DETECTED");
            throw ApiException.unauthorized();
        }
        if (!old.getExpiresAt().isAfter(Instant.now())) {
            mapper.revokeRefreshToken(old.getId(), "EXPIRED", null);
            throw ApiException.unauthorized();
        }
        UserAccount user = mapper.findById(old.getUserId());
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            mapper.revokeRefreshFamily(old.getFamilyId(), "USER_INACTIVE");
            throw ApiException.unauthorized();
        }
        SessionIssue replacement = createSession(user, old.isRememberMe(), old.getFamilyId(), userAgent);
        mapper.revokeRefreshToken(old.getId(), "ROTATED", replacement.refreshId());
        return replacement;
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) return;
        RefreshTokenRecord token = mapper.lockRefreshToken(HashUtils.sha256(rawRefreshToken));
        if (token != null && token.getRevokedAt() == null) mapper.revokeRefreshToken(token.getId(), "LOGOUT", null);
    }

    public Map<String, Object> session(CurrentUser currentUser) {
        UserAccount user = mapper.findById(currentUser.id());
        if (user == null || !"ACTIVE".equals(user.getStatus())) throw ApiException.unauthorized();
        return sessionData(user, currentUser.accessExpiresAt());
    }

    @Transactional
    public void forgotPassword(AuthRequests.ForgotPassword request) {
        String studentNo = request.studentNo().toUpperCase(Locale.ROOT);
        rateLimit.check("forgot:" + HashUtils.sha256(studentNo), 3, Duration.ofHours(1));
        UserAccount user = mapper.findByStudentNo(studentNo);
        if (user == null || user.getSchoolEmail() == null || !"ACTIVE".equals(user.getStatus())) return;
        String token = HashUtils.randomToken(32);
        mapper.insertPasswordReset(user.getId(), HashUtils.sha256(token), Instant.now().plus(Duration.ofMinutes(30)));
        events.publishEvent(new PasswordResetRequested(user.getSchoolEmail(), user.getName(), token));
    }

    @Transactional
    public void resetPassword(AuthRequests.ResetPassword request) {
        String hash = HashUtils.sha256(request.token());
        Long userId = mapper.lockValidPasswordReset(hash);
        if (userId == null) {
            throw new ApiException(HttpStatus.GONE, "RESET_TOKEN_INVALID", "重置链接无效、已过期或已使用");
        }
        mapper.updatePassword(userId, passwordEncoder.encode(request.newPassword()));
        mapper.consumePasswordReset(hash);
        mapper.revokeAllUserRefreshTokens(userId, "PASSWORD_CHANGED");
    }

    private SessionIssue createSession(UserAccount user, boolean rememberMe, String familyId, String userAgent) {
        Duration refreshTtl = rememberMe ? REMEMBER_REFRESH_TTL : NORMAL_REFRESH_TTL;
        String rawRefresh = HashUtils.randomToken(32);
        RefreshTokenRecord refresh = new RefreshTokenRecord();
        refresh.setUserId(user.getId());
        refresh.setFamilyId(familyId == null ? UUID.randomUUID().toString() : familyId);
        refresh.setTokenHash(HashUtils.sha256(rawRefresh));
        refresh.setRememberMe(rememberMe);
        refresh.setExpiresAt(Instant.now().plus(refreshTtl));
        mapper.insertRefreshToken(refresh, HashUtils.sha256(userAgent == null ? "" : userAgent));

        JwtService.IssuedAccessToken access = jwtService.issue(user);
        String csrf = HashUtils.randomToken(24);
        return new SessionIssue(sessionData(user, access.expiresAt()), access.value(), rawRefresh, csrf,
                refreshTtl, refresh.getId());
    }

    public Map<String, Object> sessionData(UserAccount user, Instant expiresAt) {
        Map<String, Object> department = Map.of(
                "id", Long.toString(user.getDepartmentId()),
                "code", user.getDepartmentCode(),
                "name", user.getDepartmentName());
        Map<String, Object> sessionUser = new java.util.LinkedHashMap<>();
        sessionUser.put("id", Long.toString(user.getId()));
        sessionUser.put("name", user.getName());
        sessionUser.put("avatarUrl", user.getAvatarMediaId() == null ? null
                : "/api/v1/media/" + user.getAvatarMediaId() + "/content");
        sessionUser.put("department", department);
        sessionUser.put("role", user.getRole());
        sessionUser.put("studentNo", user.getStudentNo());
        sessionUser.put("schoolEmail", user.getSchoolEmail());
        sessionUser.put("status", user.getStatus());
        sessionUser.put("permissions", permissions(user.getRole()));
        return Map.of("user", sessionUser, "accessExpiresAt", expiresAt);
    }

    private List<String> permissions(String role) {
        List<String> base = new java.util.ArrayList<>(List.of("REPORT_CREATE", "REPORT_INTERACT"));
        if ("LEADER".equals(role) || "ADMIN".equals(role)) {
            base.addAll(List.of("REPORT_MODERATE", "ANALYTICS_DEPARTMENT"));
        }
        if ("ADMIN".equals(role)) base.addAll(List.of("USER_ADMIN", "SETTINGS_ADMIN"));
        return base;
    }

    private long parseId(String value) {
        try { return Long.parseLong(value); }
        catch (NumberFormatException exception) { throw ApiException.badRequest("编号无效"); }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    public record SessionIssue(
            Map<String, Object> data,
            String accessToken,
            String refreshToken,
            String csrfToken,
            Duration refreshTtl,
            Long refreshId
    ) {}
}

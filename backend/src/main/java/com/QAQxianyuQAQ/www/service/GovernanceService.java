package com.QAQxianyuQAQ.www.service;

import com.QAQxianyuQAQ.www.common.response.PageData;
import com.QAQxianyuQAQ.www.exception.ApiException;
import com.QAQxianyuQAQ.www.util.CursorCodec;
import com.QAQxianyuQAQ.www.util.TextSanitizer;
import com.QAQxianyuQAQ.www.filter.RequestIdFilter;
import com.QAQxianyuQAQ.www.dto.AdminRequests;
import com.QAQxianyuQAQ.www.dto.SystemSettings;
import com.QAQxianyuQAQ.www.mapper.GovernanceMapper;
import com.QAQxianyuQAQ.www.entity.UserAccount;
import com.QAQxianyuQAQ.www.mapper.IdentityMapper;
import com.QAQxianyuQAQ.www.mapper.NotificationMapper;
import com.QAQxianyuQAQ.www.entity.ReportRecord;
import com.QAQxianyuQAQ.www.mapper.ReportMapper;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GovernanceService {
    private final GovernanceMapper mapper;
    private final IdentityMapper identityMapper;
    private final ReportMapper reportMapper;
    private final ReportService reports;
    private final OrganizationService organization;
    private final NotificationMapper notifications;
    private final CursorCodec cursors;

    public GovernanceService(GovernanceMapper mapper, IdentityMapper identityMapper, ReportMapper reportMapper,
                             ReportService reports, OrganizationService organization,
                             NotificationMapper notifications, CursorCodec cursors) {
        this.mapper = mapper;
        this.identityMapper = identityMapper;
        this.reportMapper = reportMapper;
        this.reports = reports;
        this.organization = organization;
        this.notifications = notifications;
        this.cursors = cursors;
    }

    @Transactional
    public Map<String, Object> setPinned(CurrentUser user, long reportId, boolean pinned) {
        ReportRecord report = reports.requireVisible(user, reportId);
        boolean allowed = user.isAdmin() || (user.isLeader() && report.getDepartmentId() == user.departmentId());
        if (!allowed || "PRIVATE".equals(report.getVisibility())) throw ApiException.notFound();
        reportMapper.setPinned(reportId, user.id(), pinned);
        return reports.detail(user, reportId);
    }

    @Transactional
    public Map<String, Object> setFeatured(CurrentUser user, long reportId, boolean featured) {
        requireAdmin(user);
        ReportRecord report = reports.requireVisible(user, reportId);
        if (featured && report.getFavoriteCount() < 3) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "FEATURE_THRESHOLD_NOT_MET", "收藏数不足 3，尚未进入精华候选");
        }
        reportMapper.setFeatured(reportId, user.id(), featured);
        if (featured && report.getAuthorId() != user.id()) notifications.notifyFeatured(report.getAuthorId(), reportId);
        return reports.detail(user, reportId);
    }

    public PageData<Map<String, Object>> users(CurrentUser actor, Long departmentId, String role,
                                                String status, String q, String cursor, int limit) {
        requireAdmin(actor);
        List<UserAccount> fetched = mapper.listUsers(departmentId, role, status,
                q == null ? null : TextSanitizer.plainText(q), cursors.decode(cursor), limit + 1);
        boolean more = fetched.size() > limit;
        List<UserAccount> page = more ? fetched.subList(0, limit) : fetched;
        String next = more ? cursors.encode(page.get(page.size() - 1).getId()) : null;
        return new PageData<>(page.stream().map(this::adminUserView).toList(),
                new PageData.CursorPage(next, more));
    }

    @Transactional
    public Map<String, Object> updateUser(CurrentUser actor, long userId, AdminRequests.UpdateUser request) {
        requireAdmin(actor);
        boolean any = request.departmentId() != null || request.role() != null || request.status() != null;
        if (!any) throw ApiException.badRequest("至少提供一个需要修改的字段");
        Long departmentId = request.departmentId() == null ? null : parseId(request.departmentId());
        if (departmentId != null && !identityMapper.activeDepartmentExists(departmentId)) {
            throw ApiException.badRequest("部门不存在或已停用");
        }
        if (mapper.updateUser(userId, departmentId,
                request.role() == null ? null : request.role().name(),
                request.status() == null ? null : request.status().name()) == 0) throw ApiException.notFound();
        mapper.insertUserAudit(actor.id(), userId, RequestIdFilter.currentRequestId());
        UserAccount updated = identityMapper.findById(userId);
        return adminUserView(updated);
    }

    public SystemSettings settings(CurrentUser user) {
        requireAdmin(user);
        return readSettings();
    }

    @Transactional
    public SystemSettings updateSettings(CurrentUser user, AdminRequests.UpdateSettings request) {
        requireAdmin(user);
        boolean any = request.anonymousCommentsEnabled() != null || request.reportReminderEnabled() != null
                || request.reportReminderTime() != null;
        if (!any) throw ApiException.badRequest("至少提供一个需要修改的字段");
        if (request.anonymousCommentsEnabled() != null) mapper.updateSetting("anonymous_comments_enabled",
                request.anonymousCommentsEnabled().toString(), user.id());
        if (request.reportReminderEnabled() != null) mapper.updateSetting("report_reminder_enabled",
                request.reportReminderEnabled().toString(), user.id());
        if (request.reportReminderTime() != null) mapper.updateSetting("report_reminder_time",
                "\"" + request.reportReminderTime() + "\"", user.id());
        return readSettings();
    }

    private SystemSettings readSettings() {
        return new SystemSettings(Boolean.parseBoolean(mapper.setting("anonymous_comments_enabled")),
                Boolean.parseBoolean(mapper.setting("report_reminder_enabled")),
                mapper.setting("report_reminder_time"));
    }

    private Map<String, Object> adminUserView(UserAccount user) {
        Map<String, Object> view = new LinkedHashMap<>(organization.summaryView(user));
        view.put("studentNo", user.getStudentNo());
        view.put("schoolEmail", user.getSchoolEmail());
        view.put("status", user.getStatus());
        view.put("permissions", permissions(user.getRole()));
        view.put("bio", user.getBio());
        view.put("createdAt", user.getCreatedAt());
        view.put("lastLoginAt", user.getLastLoginAt());
        view.put("failedLoginCount", user.getFailedLoginCount());
        view.put("lockedUntil", user.getLockedUntil());
        view.put("tokenVersion", user.getTokenVersion());
        return view;
    }

    private List<String> permissions(String role) {
        java.util.ArrayList<String> values = new java.util.ArrayList<>(List.of("REPORT_CREATE", "REPORT_INTERACT"));
        if (!"MEMBER".equals(role)) values.addAll(List.of("REPORT_MODERATE", "ANALYTICS_DEPARTMENT"));
        if ("ADMIN".equals(role)) values.addAll(List.of("USER_ADMIN", "SETTINGS_ADMIN"));
        return values;
    }

    private void requireAdmin(CurrentUser user) {
        if (!user.isAdmin()) throw ApiException.forbidden("仅主席团管理员可执行此操作");
    }

    private long parseId(String value) {
        try {
            long id = Long.parseLong(value);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException exception) {
            throw ApiException.badRequest("编号无效");
        }
    }
}

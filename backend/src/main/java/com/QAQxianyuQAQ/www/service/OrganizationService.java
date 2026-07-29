package com.QAQxianyuQAQ.www.service;

import com.QAQxianyuQAQ.www.common.response.PageData;
import com.QAQxianyuQAQ.www.exception.ApiException;
import com.QAQxianyuQAQ.www.util.CursorCodec;
import com.QAQxianyuQAQ.www.util.TextSanitizer;
import com.QAQxianyuQAQ.www.entity.UserAccount;
import com.QAQxianyuQAQ.www.mapper.IdentityMapper;
import com.QAQxianyuQAQ.www.dto.ProfileUpdateRequest;
import com.QAQxianyuQAQ.www.entity.Department;
import com.QAQxianyuQAQ.www.mapper.OrganizationMapper;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizationService {
    private final OrganizationMapper mapper;
    private final IdentityMapper identityMapper;
    private final CursorCodec cursors;

    public OrganizationService(OrganizationMapper mapper, IdentityMapper identityMapper, CursorCodec cursors) {
        this.mapper = mapper;
        this.identityMapper = identityMapper;
        this.cursors = cursors;
    }

    public List<Map<String, Object>> departments() {
        return mapper.listDepartments().stream().map(this::departmentView).toList();
    }

    public PageData<Map<String, Object>> members(CurrentUser user, String departmentId, String q,
                                                  String cursor, int limit) {
        long targetDepartment = departmentId == null ? user.departmentId() : parseId(departmentId);
        if (!user.isAdmin() && targetDepartment != user.departmentId()) {
            throw ApiException.forbidden("只能查询本部门成员");
        }
        List<UserAccount> fetched = mapper.listMembers(targetDepartment,
                q == null ? null : TextSanitizer.plainText(q), cursors.decode(cursor), limit + 1);
        boolean more = fetched.size() > limit;
        List<UserAccount> page = more ? fetched.subList(0, limit) : fetched;
        String next = more ? cursors.encode(page.get(page.size() - 1).getId()) : null;
        return new PageData<>(page.stream().map(this::summaryView).toList(),
                new PageData.CursorPage(next, more));
    }

    public Map<String, Object> profile(CurrentUser user) {
        UserAccount account = requireAccount(user.id());
        Map<String, Object> view = new LinkedHashMap<>(summaryView(account));
        view.put("studentNo", account.getStudentNo());
        view.put("schoolEmail", account.getSchoolEmail());
        view.put("status", account.getStatus());
        view.put("permissions", permissions(account.getRole()));
        view.put("bio", account.getBio());
        view.put("createdAt", account.getCreatedAt());
        return view;
    }

    @Transactional
    public Map<String, Object> updateProfile(CurrentUser user, ProfileUpdateRequest request) {
        boolean any = request.name() != null || request.schoolEmail() != null
                || request.bio() != null || request.avatarMediaId() != null;
        if (!any) throw ApiException.badRequest("至少提供一个需要修改的字段");
        Long avatarId = request.avatarMediaId() == null ? null : parseId(request.avatarMediaId());
        if (avatarId != null && !mapper.ownedMediaExists(avatarId, user.id())) {
            throw ApiException.badRequest("头像媒体不存在或不属于当前用户");
        }
        mapper.updateProfile(user.id(), cleanNullable(request.name()),
                normalizeEmail(request.schoolEmail()), request.schoolEmail() != null,
                cleanNullable(request.bio()), request.bio() != null,
                avatarId, request.avatarMediaId() != null);
        if (avatarId != null) mapper.bindAvatar(avatarId, user.id());
        return profile(user);
    }

    public Map<String, Object> summaryView(UserAccount user) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", Long.toString(user.getId()));
        view.put("name", user.getName());
        view.put("avatarUrl", user.getAvatarMediaId() == null ? null
                : "/api/v1/media/" + user.getAvatarMediaId() + "/content");
        Department department = new Department();
        department.setId(user.getDepartmentId());
        department.setCode(user.getDepartmentCode());
        department.setName(user.getDepartmentName());
        view.put("department", departmentView(department));
        view.put("role", user.getRole());
        return view;
    }

    public Map<String, Object> departmentView(Department department) {
        return Map.of("id", Long.toString(department.getId()), "code", department.getCode(),
                "name", department.getName());
    }

    private UserAccount requireAccount(long id) {
        UserAccount user = identityMapper.findById(id);
        if (user == null) throw ApiException.unauthorized();
        return user;
    }

    private List<String> permissions(String role) {
        java.util.ArrayList<String> values = new java.util.ArrayList<>(List.of("REPORT_CREATE", "REPORT_INTERACT"));
        if (!"MEMBER".equals(role)) values.addAll(List.of("REPORT_MODERATE", "ANALYTICS_DEPARTMENT"));
        if ("ADMIN".equals(role)) values.addAll(List.of("USER_ADMIN", "SETTINGS_ADMIN"));
        return values;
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

    private String cleanNullable(String value) {
        return value == null ? null : TextSanitizer.plainText(value);
    }

    private String normalizeEmail(String email) {
        return email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}

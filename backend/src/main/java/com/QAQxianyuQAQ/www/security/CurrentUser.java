package com.QAQxianyuQAQ.www.security;

import com.QAQxianyuQAQ.www.entity.UserAccount;
import java.security.Principal;
import java.time.Instant;

public record CurrentUser(long id, long departmentId, String role, int tokenVersion,
                          Instant accessExpiresAt) implements Principal {
    @Override
    public String getName() {
        return Long.toString(id);
    }

    public boolean isAdmin() { return "ADMIN".equals(role); }
    public boolean isLeader() { return "LEADER".equals(role); }

    public static CurrentUser from(UserAccount user, Instant accessExpiresAt) {
        return new CurrentUser(user.getId(), user.getDepartmentId(), user.getRole(), user.getTokenVersion(),
                accessExpiresAt);
    }
}

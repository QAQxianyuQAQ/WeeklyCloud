package com.QAQxianyuQAQ.www.dto;

import jakarta.validation.constraints.Pattern;

public final class AdminRequests {
    private AdminRequests() {}

    public record UpdateUser(
            @Pattern(regexp = "^[1-9][0-9]*$") String departmentId,
            Role role,
            Status status
    ) {}

    public record UpdateSettings(
            Boolean anonymousCommentsEnabled,
            Boolean reportReminderEnabled,
            @Pattern(regexp = "^(MON|TUE|WED|THU|FRI|SAT|SUN) ([01][0-9]|2[0-3]):[0-5][0-9]$")
            String reportReminderTime
    ) {}

    public enum Role { MEMBER, LEADER, ADMIN }
    public enum Status { PENDING, ACTIVE, DISABLED }
}
